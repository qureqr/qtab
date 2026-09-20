import java.security.MessageDigest

plugins {
    java
}

group = "dev.qchat"
version = "3.0.0"

repositories {
    mavenCentral()
    maven("https://jitpack.io")
    maven {
        name = "papermc"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.20.6-R0.1-SNAPSHOT")
    compileOnly("net.luckperms:api:5.5")
    compileOnly("com.github.NEZNAMY:TAB-API:6.1.2")
    testImplementation("io.papermc.paper:paper-api:1.20.6-R0.1-SNAPSHOT")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

tasks {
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

// Compile against the oldest API, then verify source and bytecode on the second target's classpath.
val paper12111Compile = configurations.create("paper12111Compile") {
    extendsFrom(configurations.compileOnly.get())
}
val paper12111Test = configurations.create("paper12111Test") {
    extendsFrom(configurations.testImplementation.get(), configurations.testRuntimeOnly.get())
}
dependencies {
    add(paper12111Compile.name, "io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    add(paper12111Test.name, "io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
}
val compilePaper12111 by tasks.registering(JavaCompile::class) {
    group = "verification"
    source(sourceSets.main.get().allJava)
    classpath = paper12111Compile
    destinationDirectory = layout.buildDirectory.dir("compatibility/classes-1.21.11")
    javaCompiler = javaToolchains.compilerFor { languageVersion = JavaLanguageVersion.of(21) }
}
val testPaper12111 by tasks.registering(Test::class) {
    group = "verification"
    description = "Runs baseline-compiled classes on the Paper 1.21.11 API classpath (not a server test)."
    useJUnitPlatform()
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().output + sourceSets.main.get().output + paper12111Test
}
tasks.check { dependsOn(compilePaper12111, testPaper12111) }

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
    options.compilerArgs.add("-Xlint:deprecation")
}

tasks.jar {
    archiveFileName = "qchat.jar"
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

val buildResourcePack by tasks.registering(Zip::class) {
    group = "build"
    description = "Builds the QChat resource pack with the correct ZIP root."
    from(layout.projectDirectory.dir("resource-pack")) {
        include("pack.mcmeta", "assets/**")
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

val buildResourcePack1206 by tasks.registering(Zip::class) {
    group = "build"
    description = "Builds the Minecraft 1.20.6 pack using shared art and legacy shader interfaces."
    from(layout.projectDirectory.dir("resource-pack")) {
        include("assets/**")
        exclude("assets/minecraft/shaders/core/**")
    }
    from(layout.projectDirectory.dir("resource-pack-1.20.6"))
    archiveFileName = "qchat-resource-pack-1.20.6.zip"
    destinationDirectory = layout.buildDirectory
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

val hashResourcePack1206 by tasks.registering {
    group = "build"
    dependsOn(buildResourcePack1206)
    val archive = buildResourcePack1206.flatMap { it.archiveFile }
    val hashFile = layout.buildDirectory.file("qchat-resource-pack-1.20.6.sha1")
    inputs.file(archive)
    outputs.file(hashFile)
    doLast {
        val digest = MessageDigest.getInstance("SHA-1").digest(archive.get().asFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        hashFile.get().asFile.writeText("$digest\n")
    }
}

tasks.build {
    dependsOn(hashResourcePack, hashResourcePack1206)
}
