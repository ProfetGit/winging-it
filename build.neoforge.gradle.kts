plugins {
    id("net.neoforged.moddev")
}

val mc = stonecutter.current.version
val javaVer = if (mc.startsWith("1.")) 21 else 25
val modId = property("mod.id") as String
val mcNext = mc.split(".").let { "${it[0]}.${it[1].toInt() + 1}" }

version = "${property("mod.version")}+$mc-neoforge"
group = property("mod.group") as String
base.archivesName = modId

neoForge {
    version = property("deps.neoforge") as String

    runs {
        register("client") {
            client()
            gameDirectory = file("run/")
            programArguments.addAll("--username", "Builder")
        }
        register("server") {
            server()
            gameDirectory = file("run-server/")
        }
    }

    mods {
        register(modId) {
            sourceSet(sourceSets["main"])
        }
    }
}

java {
    sourceCompatibility = JavaVersion.toVersion(javaVer)
    targetCompatibility = JavaVersion.toVersion(javaVer)
}

tasks.withType<JavaCompile>().configureEach {
    options.release = if (name == "emfStubs") 17 else javaVer
    options.encoding = "UTF-8"
}

tasks.processResources {
    exclude("fabric.mod.json", "META-INF/mods.toml")
    val props = mapOf(
        "version" to project.version.toString(),
        "mc" to mc,
        "mc_next" to mcNext,
        "name" to project.property("mod.name"),
        "description" to project.property("mod.description"),
        "author" to project.property("mod.author"),
        "homepage" to project.property("mod.homepage"),
    )
    inputs.properties(props)
    filesMatching("META-INF/neoforge.mods.toml") { expand(props) }
}

tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE"))
}

// Compile-time stand-ins for the optional Entity Model Features hook (compat/EmfHook). Never shipped.
val emfStubs = tasks.register<JavaCompile>("emfStubs") {
    source(rootProject.fileTree("dev/stubs/emf"))
    classpath = files()
    destinationDirectory = layout.buildDirectory.dir("emf-stubs")
    sourceCompatibility = "17"
    targetCompatibility = "17"
}

dependencies {
    compileOnly(files(layout.buildDirectory.dir("emf-stubs")).builtBy(emfStubs))
}

// dev/renames.json: the names that differ from 26.3
extra["mcVersion"] = mc
apply(from = rootProject.file("../../tools/Backport/renames.gradle.kts"))

// What this version and loader leave out, and Fabric's names turned to the mod's own layer (dev/port.gradle.kts)
apply(from = rootProject.file("dev/port.gradle.kts"))

// The shared Profet settings screen, nested in the jar (tools/ProfetSettings/STATUS.md)
apply(from = rootProject.file("../../tools/ProfetSettings/mod/consumer.gradle.kts"))
