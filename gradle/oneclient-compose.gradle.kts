// Optional OneClient UI: Kotlin Compose pages rendered by OneConfig's own UI kit.
// Only the OneConfig/PolyPlus target compiles them; Java code reaches them reflectively,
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

val oneClientUiVersion = "1.11.1"
val designUiVersion = "0.1.0"
val sourceSets = extensions.getByType<SourceSetContainer>()

extensions.configure<KotlinJvmProjectExtension> {
    jvmToolchain(21)
}
sourceSets.named("client") {
    extensions.getByName<org.gradle.api.file.SourceDirectorySet>("kotlin")
        .srcDir(rootProject.file("src/oneclient/kotlin"))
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
    "modCompileOnly"(files(compileOnlyMod("org.polyfrost:polycompose-1.21.11-fabric:3.1.4", "polycompose")))
    "modCompileOnly"(files(compileOnlyMod("org.polyfrost.oneconfig:1.21.11-fabric:$oneClientUiVersion", "oneconfig")))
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
        jvmTarget.set(JvmTarget.JVM_21)
        optIn.add("org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi")
        optIn.add("org.polyfrost.design.ui.ExperimentalDesignUiApi")
    }
}
