import java.security.MessageDigest

plugins {
    java
}

group = "dev.tabupgrade"
version = "1.2.0"

repositories {
    mavenCentral()
    maven("https://jitpack.io")
    maven {
        name = "papermc"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    compileOnly("net.luckperms:api:5.5")
    compileOnly("com.github.NEZNAMY:TAB-API:6.1.2")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("net.kyori:adventure-api:4.25.0")
    testImplementation("net.kyori:adventure-text-minimessage:4.25.0")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release = 21
    }

    processResources {
        val properties = mapOf("version" to project.version)
        inputs.properties(properties)
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") {
            expand(properties)
        }
    }
}

tasks.test { useJUnitPlatform() }

tasks.jar {
    archiveFileName = "qtab.jar"
}

val buildResourcePack by tasks.registering(Zip::class) {
    group = "build"
    description = "Builds the QChat resource pack with the correct ZIP root."
    from(layout.projectDirectory.dir("resource-pack")) {
        include("pack.mcmeta", "assets/**")
        exclude(
            "assets/qchat/font/animations/**",
            "assets/qchat/textures/font/animations/**"
        )
    }
    archiveFileName = "qchat-resource-pack.zip"
    destinationDirectory = layout.buildDirectory
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

val hashResourcePack by tasks.registering {
    group = "build"
    description = "Writes the SHA-1 of qchat-resource-pack.zip."
    dependsOn(buildResourcePack)
    val archive = buildResourcePack.flatMap { it.archiveFile }
    val hashFile = layout.buildDirectory.file("qchat-resource-pack.sha1")
    inputs.file(archive)
    outputs.file(hashFile)
    doLast {
        val digest = MessageDigest.getInstance("SHA-1")
            .digest(archive.get().asFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        hashFile.get().asFile.writeText("$digest\n")
    }
}

tasks.build {
    dependsOn(hashResourcePack)
}
