plugins {
    id("dev.architectury.loom")
    `maven-publish`
}

apply(from = rootProject.file("build.mixin-resources.gradle.kts"))

version = "${property("mod.version")}+${sc.current.version}"
group = property("mod.group") as String
base.archivesName = "${property("mod.name")}-neoforge"

val requiredJava = if (sc.current.parsed >= "1.20.5") JavaVersion.VERSION_21 else JavaVersion.VERSION_17
val clientSourceSet = sourceSets.create("client")

sourceSets.main {
    java.source(clientSourceSet.java)
    resources.source(clientSourceSet.resources)
}

repositories {
    maven("https://maven.neoforged.net/releases/")
    maven("https://maven.architectury.dev/")
    maven("https://maven.fabricmc.net/")
}

loom {
	if (sc.current.parsed < "1.21.11") {
		accessWidenerPath = rootProject.file("src/main/resources/wwaypoints.accesswidener")
	}
	mods {
        register("wwaypoints") {
            sourceSet(sourceSets.main.get())
        }
    }

    runConfigs.all {
        runDirectory = rootProject.file("run/${sc.current.project}")
		project.findProperty("wwaypoints.quickPlayWorld")?.toString()?.takeIf { it.isNotBlank() }?.let {
			programArgs("--quickPlaySingleplayer", it)
		}
    }
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    mappings(loom.officialMojangMappings())
    add("neoForge", "net.neoforged:neoforge:${property("deps.neoforge")}")
    modImplementation("dev.architectury:architectury-neoforge:${property("deps.architectury")}")
    compileOnly("net.fabricmc:fabric-loader:0.18.2")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    withSourcesJar()
    sourceCompatibility = requiredJava
    targetCompatibility = requiredJava
    toolchain.languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = requiredJava.majorVersion.toInt()
}

tasks.named("compileJava") {
    dependsOn(tasks.named("stonecutterGenerateClient"))
}

tasks.named("processResources") {
    dependsOn(tasks.named("stonecutterGenerateClient"))
}

tasks.test {
    useJUnitPlatform()
    workingDir = rootProject.projectDir
}

tasks.processResources {
    exclude("fabric.mod.json", "quilt.mod.json")
    if (sc.current.parsed < "1.21.6") {
        exclude("assets/wwaypoints/shaders/core/rendertype_item_entity_translucent_cull_nofog.fsh")
    }
    val props = mapOf(
        "version" to project.property("mod.version"),
        "minecraft_version" to project.property("mod.mc_compat"),
        "java_version" to requiredJava.majorVersion,
        "javafml_version" to if (sc.current.parsed < "1.21") 3 else 4,
        "neoforge_version" to project.property("deps.neoforge"),
        "architectury_version" to project.property("deps.architectury")
    )
    inputs.properties(props)
    filesMatching("META-INF/neoforge.mods.toml") {
        expand(props)
    }
}

tasks.register<Copy>("buildAndCollect") {
    group = "build"
    description = "Builds this NeoForge jar and collects it at the repository root."
    dependsOn(tasks.named("remapJar"))
    from(tasks.named("remapJar"))
    into(rootProject.layout.buildDirectory.dir("libs/${project.property("mod.version")}"))
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = property("mod.name") as String
            artifact(tasks.named("remapJar"))
        }
    }
}
