// What differs per Minecraft version besides the Java code: which files are left out, which mixins the jar lists, and
// how older versions want their recipes, tags, advancements and item models. Applied from every build script.
// On NeoForge and Forge it also turns Fabric's names to the mod's own stand-ins (port/Fabric, port/FabricClient).
import groovy.json.JsonOutput
import groovy.json.JsonSlurper

val mcv = project.extra["mcVersion"] as String
val loader = if (project.extra.has("loader")) project.extra["loader"] as String else project.name.substringAfterLast('-')
val fabric = loader == "fabric"
val self = generateSequence(rootDir) { it.parentFile }.map { File(it, "dev/port.gradle.kts") }.first { it.exists() }
val nums = mcv.split(".").map { it.toInt() }
fun atLeast(vararg v: Int): Boolean {
    for (i in v.indices) {
        val d = nums.getOrElse(i) { 0 } - v[i]
        if (d != 0) return d > 0
    }
    return true
}

// before 26 nothing has render states: drawing lives in old/
val old = !atLeast(26, 1)
val modernMixins = listOf("AvatarRendererMixin", "BusyGameModeMixin", "CameraMixin", "FirstPersonHandsMixin", "ItemInHandLayerMixin", "PlayerModelMixin")
val oldMixins = listOf("BusyDropMixin", "CameraMixin", "ItemInHandLayerMixin", "ItemInHandRendererMixin", "LivingEntityRendererMixin", "PlayerModelMixin", "PlayerRendererMixin")

val left = mutableListOf<String>()
if (old) {
    if (atLeast(1, 20, 5)) left += "**/wingingit/old/net/**"
    // the unit tests run on the newest version only
} else left += listOf("**/wingingit/old/**", "**/mixin/old/**")

if (fabric) left += listOf("**/wingingit/port/**", "**/mixin/port/**")
else {
    left += listOf("**/settings/ModMenuEntry.java")
    if (!atLeast(1, 20, 5)) left += listOf("PayloadTypeRegistry", "ServerPlayNetworking", "ClientPlayNetworking").map { "**/old/net/$it.java" }
}

tasks.withType<JavaCompile>().configureEach { exclude(left) }
if (!fabric) tasks.matching { it.name == "compileTestJava" || it.name == "test" }.configureEach { enabled = false }

val port = "io.github.profetgit.wingingit.port"
fun side(path: String, name: String) = if (path.contains(".client") || name.startsWith("Client")) "FabricClient" else "Fabric"
val turns: List<Pair<Regex, (MatchResult) -> String>> = listOf<Pair<Regex, (MatchResult) -> String>>(
    Regex("import net\\.fabricmc\\.([\\w.]+)\\.(\\w+);") to { m -> "import $port.${side("." + m.groupValues[1], m.groupValues[2])}.${m.groupValues[2]};" },
    Regex("import io\\.github\\.profetgit\\.wingingit\\.old\\.net\\.(PayloadTypeRegistry|ServerPlayNetworking|ClientPlayNetworking);") to
        { m -> "import $port.${side("", m.groupValues[1])}.${m.groupValues[1]};" },
    Regex("\\bRegistry\\.register\\(") to { _ -> "$port.Fabric.register(" },
    Regex("\\bStats\\.CUSTOM\\.get\\((GLIDE_ONE_CM, StatFormatter\\.DISTANCE)\\);") to { m -> "$port.Fabric.later(() -> Stats.CUSTOM.get(${m.groupValues[1]}));" },
    Regex("\\b(player\\((?:server|mc)\\)|player|p)\\.((?:get|set|has|remove)Attached(?:OrElse)?)\\(") to { m -> "$port.Fabric.${m.groupValues[2]}(${m.groupValues[1]}, " },
    Regex("mc\\.getModelManager\\(\\)\\.getModel\\(model\\(name\\)\\)") to { _ -> "$port.FabricClient.model(model(name))" },
    Regex("\"fabric\"(, TestCompat)") to { m -> "$port.Fabric.loader${m.groupValues[1]}" },
) + (if (loader == "neoforge" && old) listOf<Pair<Regex, (MatchResult) -> String>>(
    // the loader's own version of the method takes any living entity, and the game calls that one
    Regex("(hurtAndBreak\\(ILnet/minecraft/server/level/ServerLevel;)Lnet/minecraft/server/level/ServerPlayer;") to { m -> "${m.groupValues[1]}Lnet/minecraft/world/entity/LivingEntity;" },
) else if (loader == "neoforge") listOf<Pair<Regex, (MatchResult) -> String>>(
    Regex("method = \"processDurabilityChange\"") to { _ -> "method = \"processDurabilityChange(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)I\"" },
) else if (loader == "forge" && !atLeast(1, 21)) listOf<Pair<Regex, (MatchResult) -> String>>(
    // Forge moved the work of changeDimension(level) into one with a teleporter
    Regex("method = \"changeDimension\", at = @At\\(\"HEAD\"\\)\\)(\\s+private void wingingit.teleport\\(ServerLevel level, )") to { m ->
        "method = \"changeDimension(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraftforge/common/util/ITeleporter;)Lnet/minecraft/world/entity/Entity;\", at = @At(\"HEAD\"), remap = false)" +
            "${m.groupValues[1]}net.minecraftforge.common.util.ITeleporter way, " },
) else emptyList<Pair<Regex, (MatchResult) -> String>>()) + (if (old) emptyList<Pair<Regex, (MatchResult) -> String>>() else listOf<Pair<Regex, (MatchResult) -> String>>(
    Regex("\\b(a|state)\\.getData\\(GlidePose\\.KEY\\)") to { m -> "$port.FabricClient.data(${m.groupValues[1]})" },
    Regex("\\bstate\\.setData\\(GlidePose\\.KEY, ") to { _ -> "$port.FabricClient.data(state, " },
))
if (!fabric) tasks.matching { it.name == "applyRenames" || it.name == "prepSources" }.configureEach {
    inputs.file(self)
    doLast {
        outputs.files.asFileTree.filter { it.extension == "java" && !it.path.contains("/port/") }.forEach { f ->
            val before = f.readText()
            val after = turns.fold(before) { text: String, turn: Pair<Regex, (MatchResult) -> String> -> turn.first.replace(text, turn.second) }
            if (after != before) f.writeText(after)
        }
    }
}

tasks.named<ProcessResources>("processResources") {
    inputs.file(self)
    inputs.property("loader", loader)
    if (old) exclude("assets/wingingit/items/**", "data/wingingit/recipe/glider_dyed.json")
    doLast {
        fun edit(path: String, change: (MutableMap<String, Any?>) -> Unit) {
            val f = File(destinationDir, path)
            @Suppress("UNCHECKED_CAST")
            val json = JsonSlurper().parse(f) as MutableMap<String, Any?>
            change(json)
            write(f, json)
        }
        if (!fabric) edit("wingingit.mixins.json") { json ->
            @Suppress("UNCHECKED_CAST")
            json["mixins"] = (json["mixins"] as List<String>) + "port.PlayerDataMixin"
            @Suppress("UNCHECKED_CAST")
            json["client"] = (json["client"] as List<String>) + listOf("AddLayer", "PlayerLayerMixin", "LevelDrawMixin", if (old) "ItemModelMixin" else "PoseStateMixin").map { "port.$it" }
            if (loader == "forge" && !atLeast(1, 21)) json["refmap"] = "wingingit.refmap.json"
        }
        // until 26.3 an advancement names one recipe, not a list of them
        if (!old && !atLeast(26, 3)) edit("data/wingingit/advancement/recipes/tools/glider.json") { json ->
            @Suppress("UNCHECKED_CAST")
            val how = (json["criteria"] as Map<String, MutableMap<String, MutableMap<String, Any?>>>).getValue("has_the_recipe").getValue("conditions")
            how.remove("recipes")?.let { how["recipe"] = it }
        }
        if (!old) return@doLast
        edit("wingingit.mixins.json") { json ->
            @Suppress("UNCHECKED_CAST")
            val client = (json["client"] as List<String>).filter { name -> modernMixins.none { name == "client.$it" } }
            json["client"] = client + oldMixins.map { "old.$it" }
            if (!atLeast(1, 20, 5)) json["compatibilityLevel"] = "JAVA_17"
        }
        olden(destinationDir)
    }
}

fun write(f: File, json: Any?) {
    f.parentFile.mkdirs()
    f.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(json)) + "\n")
}

/** Item model, recipe, tags and advancements the way 1.21.1 and 1.20.1 write them. */
@Suppress("UNCHECKED_CAST")
fun olden(out: File) {
    fun read(f: File) = JsonSlurper().parse(f) as MutableMap<String, Any?>
    val models = File(out, "assets/wingingit/models/item")
    val data = File(out, "data/wingingit")
    val tags = File(out, "data/minecraft/tags/item")

    // the item's own model hands it to our renderer, which picks the flat icon or the bundle
    val icon = File(models, "glider.json")
    if (!icon.readText().contains("builtin/entity")) {
        icon.copyTo(File(models, "glider_flat.json"), true)
        write(icon, mapOf("parent" to "minecraft:builtin/entity", "gui_light" to "front",
            "textures" to mapOf("particle" to "wingingit:item/glider_bundle_cloth")))
    }

    val components = atLeast(1, 20, 5)
    fun ingredient(v: Any?): Any? = if (v !is String) v else if (v.startsWith("#")) mapOf("tag" to v.drop(1)) else mapOf("item" to v)
    write(File(data, "recipe/glider_banner.json"), mapOf("type" to "wingingit:banner", "category" to "equipment"))
    for (f in File(data, "recipe").listFiles().orEmpty()) {
        val r = read(f)
        if (r["type"] == "wingingit:banner") continue
        (r["key"] as Map<String, Any?>?)?.let { r["key"] = it.mapValues { e -> ingredient(e.value) } }
        if (!components) r["result"] = mapOf("item" to (r["result"] as Map<String, Any?>)["id"])
        write(f, r)
    }
    for (f in File(data, "advancement").walkTopDown().filter { it.extension == "json" }) {
        val a = read(f)
        if (!components) (a["display"] as MutableMap<String, Any?>?)?.let { d ->
            val shown = d["icon"] as MutableMap<String, Any?>
            shown.remove("id")?.let { shown["item"] = it }
        }
        for (c in (a["criteria"] as Map<String, MutableMap<String, Any?>>).values) {
            val how = c["conditions"] as MutableMap<String, Any?>
            how.remove("recipes")?.let { how["recipe"] = it }
            if (!components) (how["items"] as List<MutableMap<String, Any?>>?)?.forEach { i ->
                val id = i["items"] as? String ?: return@forEach
                if (id.startsWith("#")) { i.remove("items"); i["tag"] = id.drop(1) } else i["items"] = listOf(id)
            }
        }
        write(f, a)
    }
    if (components) write(File(tags, "dyeable.json"), mapOf("values" to listOf("wingingit:glider")))
    else for ((from, to) in listOf("wingingit/recipe" to "wingingit/recipes", "wingingit/advancement" to "wingingit/advancements",
            "wingingit/tags/block" to "wingingit/tags/blocks", "minecraft/tags/item" to "minecraft/tags/items")) {
        val dir = File(out, "data/$from")
        if (!dir.exists()) continue
        dir.copyRecursively(File(out, "data/$to"), true)
        dir.deleteRecursively()
    }
}
