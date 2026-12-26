// What differs per Minecraft version besides the Java code: which files are left out, which mixins the jar lists, and
// how older versions want their recipes, tags, advancements and item models. Applied from both build scripts.
import groovy.json.JsonOutput
import groovy.json.JsonSlurper

val mcv = project.extra["mcVersion"] as String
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
val oldMixins = listOf("BusyDropMixin", "CameraMixin", "ItemInHandLayerMixin", "ItemInHandRendererMixin", "PlayerModelMixin", "PlayerRendererMixin")

val left = mutableListOf<String>()
if (old) {
    left += "**/client/settings/Stage3d.java"
    if (atLeast(1, 20, 5)) left += "**/wingingit/old/net/**"
    // the unit tests run on the newest version only
} else left += listOf("**/wingingit/old/**", "**/mixin/old/**")

tasks.withType<JavaCompile>().configureEach { exclude(left) }

tasks.named<ProcessResources>("processResources") {
    inputs.file(rootProject.file("dev/port.gradle.kts"))
    if (old) exclude("assets/wingingit/items/**", "data/wingingit/recipe/glider_dyed.json")
    doLast {
        if (!old) return@doLast
        fun edit(path: String, change: (MutableMap<String, Any?>) -> Unit) {
            val f = File(destinationDir, path)
            @Suppress("UNCHECKED_CAST")
            val json = JsonSlurper().parse(f) as MutableMap<String, Any?>
            change(json)
            write(f, json)
        }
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
