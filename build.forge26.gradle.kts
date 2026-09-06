import org.gradle.api.tasks.bundling.AbstractArchiveTask

plugins {
    id("dev.architectury.loom-no-remap")
    `maven-publish`
}

apply(from = rootProject.file("build.mixin-resources.gradle.kts"))
apply(from = rootProject.file("gradle/development-tools.gradle.kts"))

version = "${property("mod.version")}+mc${sc.current.version}"
group = property("mod.group") as String
base.archivesName = "${property("mod.name")} ${property("mod.version")} Forge ${sc.current.version}"

val clientSourceSet = sourceSets.create("client")
sourceSets.main { java.source(clientSourceSet.java); resources.source(clientSourceSet.resources) }

repositories {
    maven("https://maven.minecraftforge.net/")
    maven("https://maven.fabricmc.net/")
}

loom {
    runConfigs.all { runDirectory = rootProject.file("run/${sc.current.project}") }
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    add("forge", "net.minecraftforge:forge:${sc.current.version}-${property("deps.forge")}")
    compileOnly("net.fabricmc:fabric-loader:0.19.3")
    compileOnly("io.github.llamalad7:mixinextras-common:0.5.4")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.release = 25 }
tasks.withType<AbstractArchiveTask>().configureEach { archiveVersion.set("") }
tasks.named("compileJava") { dependsOn(tasks.named("stonecutterGenerateClient")) }
tasks.named("processResources") { dependsOn(tasks.named("stonecutterGenerateClient")) }
tasks.test { useJUnitPlatform(); workingDir = rootProject.projectDir }

tasks.processResources {
    exclude("fabric.mod.json", "quilt.mod.json", "META-INF/neoforge.mods.toml")
    val props = mapOf(
        "version" to project.property("mod.version"),
        "minecraft_version" to sc.current.version,
        "javafml_version" to (project.property("deps.forge") as String).substringBefore('.'),
        "forge_version" to project.property("deps.forge")
    )
    inputs.properties(props)
    filesMatching("META-INF/mods.toml") { expand(props) }
}

tasks.register<Copy>("buildAndCollect") {
    group = "build"
    dependsOn(tasks.named("jar"))
    from(tasks.named("jar"))
    into(rootProject.layout.buildDirectory.dir("cohorts"))
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = property("mod.name") as String
            from(components["java"])
        }
    }
}
