plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
    kotlin("jvm") version "2.5.0"
}

version = project.property("mod_version") as String
group = project.property("maven_group") as String

base {
    archivesName.set("wing")
}

repositories {
    mavenCentral()
}

val launcherRuntime = configurations.create("launcherRuntime")

val isDevRun = gradle.startParameter.taskNames.any { taskName ->
    taskName.substringAfterLast(':').matches(Regex("^run[A-Z].*"))
}

val minecraftVersion = project.property(if (isDevRun) "dev_minecraft_version" else "minecraft_version") as String
val fabricVersion = project.property(if (isDevRun) "dev_fabric_version" else "fabric_version") as String

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:${project.property("loader_version")}")
    implementation("net.fabricmc:fabric-language-kotlin:1.14.4+kotlin.2.5.0")
    add(launcherRuntime.name, kotlin("stdlib"))
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricVersion")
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
