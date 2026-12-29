plugins {
    id("net.fabricmc.fabric-loom")
}

val mc = stonecutter.current.version
val modId = property("mod.id") as String

version = "${property("mod.version")}+$mc-fabric"
group = property("mod.group") as String
base.archivesName = modId

repositories {
    maven("https://maven.terraformersmc.com/") {
        name = "TerraformersMC"
        content { includeGroup("com.terraformersmc") }
    }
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
    minecraft("com.mojang:minecraft:$mc")
    implementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")

    compileOnly("com.terraformersmc:modmenu:${property("deps.modmenu")}"){ isTransitive = false }

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

loom {
    runs.named("server") {
        server()
        runDir = "run-server"
    }
    runs.named("client") {
        client()
        runDir = "run"
        programArgs("--username", "Builder")
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.withType<JavaCompile>().configureEach {
    options.release = if (name == "emfStubs") 17 else 25
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    exclude("META-INF/*.toml", "pack.mcmeta")
    val props = mapOf(
        "version" to project.version.toString(),
        "mc" to mc,
        "name" to project.property("mod.name"),
        "description" to project.property("mod.description"),
        "author" to project.property("mod.author"),
        "homepage" to project.property("mod.homepage"),
        "fabric_loader" to project.property("deps.fabric_loader"),
        "mc_range" to ((findProperty("deps.mc_range") as String?) ?: "~$mc"),
        "java" to "25",
    )
    inputs.properties(props)
    filesMatching("fabric.mod.json") { expand(props) }
}

tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE"))
}

// dev/renames.json: the names that differ from 26.3
extra["mcVersion"] = mc
if (mc != "26.3") apply(from = rootProject.file("../../tools/Backport/renames.gradle.kts"))

// What older versions leave out (dev/port.gradle.kts)
apply(from = rootProject.file("dev/port.gradle.kts"))

// The shared Profet settings screen, nested in the jar (tools/ProfetSettings/STATUS.md)
apply(from = rootProject.file("../../tools/ProfetSettings/mod/consumer.gradle.kts"))
