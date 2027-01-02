plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.compose") version "2.5.0"
}

version = project.property("mod_version") as String
group = project.property("maven_group") as String

base {
    archivesName.set("wing")
}

repositories {
    mavenCentral()
    google()
    maven("https://repo.polyfrost.org/releases")
}

val launcherRuntime = configurations.create("launcherRuntime")

dependencies {
    minecraft("com.mojang:minecraft:${project.property("minecraft_version")}")
    implementation("net.fabricmc:fabric-loader:${project.property("loader_version")}")
    implementation("net.fabricmc:fabric-language-kotlin:1.14.4+kotlin.2.5.0")
    // PolyCompose ships Compose as nested jars, so bundling it also brings Compose along.
    implementation("org.polyfrost:polycompose-26.4-fabric:${project.property("polycompose_version")}")
    include("org.polyfrost:polycompose-26.4-fabric:${project.property("polycompose_version")}")
    compileOnly("org.jetbrains.compose.runtime:runtime-desktop:${project.property("compose_version")}")
    compileOnly("org.jetbrains.compose.foundation:foundation-desktop:${project.property("compose_version")}")
    compileOnly("org.jetbrains.compose.animation:animation-core-desktop:${project.property("compose_version")}")
    add(launcherRuntime.name, kotlin("stdlib"))
    implementation("net.fabricmc.fabric-api:fabric-api:${project.property("fabric_version")}")
}

tasks.jar {
    manifest {
        attributes["Main-Class"] = "dev.wings.launcher.Launcher"
    }
    from({
        launcherRuntime.map { file ->
            if (file.isDirectory) file else zipTree(file)
        }
    })
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.processResources {
    inputs.property("version", project.version)

    filesMatching("fabric.mod.json") {
        expand("version" to project.version)
    }
}

kotlin {
    jvmToolchain(25)
}
