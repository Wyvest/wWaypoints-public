// Optional OneClient UI: Kotlin Compose pages rendered by OneConfig's own UI kit.
// Only Fabric targets with a OneConfig build compile them; Java code reaches them reflectively,
// so every other target and installs without OneConfig never load these classes.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

apply(plugin = "org.jetbrains.kotlin.jvm")
apply(plugin = "org.jetbrains.kotlin.plugin.compose")

repositories {
    maven("https://repo.polyfrost.org/releases") {
        name = "Polyfrost"
        content { includeGroupByRegex("org[.]polyfrost.*") }
    }
    google()
}

val unobfuscated = project.name.startsWith("26.")
// stonecutter.properties.toml names the OneConfig build that serves each target and the oldest
// release to compile against, so older installs keep working.
val oneConfigMinecraft = property("deps.oneconfig_minecraft").toString()
val oneClientUiVersion = property("deps.oneconfig").toString()
val polyComposeVersion = property("deps.polycompose").toString()
val designUiVersion = "0.1.0"
val oneClientJava = if (unobfuscated) 25 else 21
val sourceSets = extensions.getByType<SourceSetContainer>()

extensions.configure<KotlinJvmProjectExtension> {
    jvmToolchain(oneClientJava)
}
fun SourceSet.kotlinSources() = extensions.getByName<org.gradle.api.file.SourceDirectorySet>("kotlin")
// Its own source set only so Stonecutter preprocesses src/oneclient; it compiles as part of client.
val oneClientSources = sourceSets.create("oneclient")
sourceSets.named("client") {
    kotlinSources().source(oneClientSources.kotlinSources())
}

dependencies {
    // Provided at runtime by the OneConfig, PolyCompose and Fabric Language Kotlin mods.
    "clientCompileOnly"("org.polyfrost.oneconfig:ui:$oneClientUiVersion") {
        exclude(group = "net.kyori")
        exclude(group = "net.hypixel")
    }
    // design-ui is the Polyfrost UI kit OneConfig 1.11+ bundles; its components follow OneClient's theme.
    "clientCompileOnly"("org.polyfrost.design:design-ui:$designUiVersion") {
        exclude(group = "net.kyori")
    }
    // OneClient notification popups, used so wWaypoints notices follow the OneClient theme.
    "clientCompileOnly"("org.polyfrost.oneconfig:notifications:$oneClientUiVersion") {
        exclude(group = "net.kyori")
        exclude(group = "net.hypixel")
    }
    "clientCompileOnly"("org.jetbrains.kotlin:kotlin-stdlib:2.4.21")
    // OneConfigComposeScreen (on PolyCompose's ComposeScreen) hosts the standalone wWaypoints windows.
    // 26.x jars already use Minecraft's own names, so only earlier versions need remapping.
    val hostMods = if (unobfuscated) "clientCompileOnly" else "modCompileOnly"
    hostMods(files(compileOnlyMod("org.polyfrost:polycompose-$oneConfigMinecraft-fabric:$polyComposeVersion", "polycompose")))
    hostMods(files(compileOnlyMod("org.polyfrost.oneconfig:$oneConfigMinecraft-fabric:$oneClientUiVersion", "oneconfig")))
}

/**
 * OneConfig and PolyCompose are built with a newer Loom than this project, which refuses to
 * remap them. Compile against copies without the Loom version stamp; they are never shipped.
 */
fun compileOnlyMod(coordinates: String, name: String): File {
    val source = configurations.detachedConfiguration(
        dependencies.create(coordinates) { isTransitive = false }
    ).singleFile
    val target = layout.buildDirectory.file("oneclient/$name-compile-only.jar").get().asFile
    if (target.exists() && target.lastModified() >= source.lastModified()) return target
    target.parentFile.mkdirs()
    java.util.zip.ZipFile(source).use { input ->
        java.util.zip.ZipOutputStream(target.outputStream()).use { output ->
            for (entry in input.entries()) {
                if (entry.name.startsWith("META-INF/jars/")) continue
                output.putNextEntry(java.util.zip.ZipEntry(entry.name))
                val bytes = input.getInputStream(entry).readBytes()
                if (entry.name == "META-INF/MANIFEST.MF") {
                    val manifest = java.util.jar.Manifest(bytes.inputStream())
                    manifest.mainAttributes.remove(java.util.jar.Attributes.Name("Fabric-Loom-Version"))
                    manifest.write(output)
                } else {
                    output.write(bytes)
                }
                output.closeEntry()
            }
        }
    }
    return target
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(oneClientJava.toString()))
        optIn.add("org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi")
        optIn.add("org.polyfrost.design.ui.ExperimentalDesignUiApi")
    }
}
