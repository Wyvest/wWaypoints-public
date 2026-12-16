import groovy.json.JsonSlurper
import java.util.zip.ZipFile
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.testing.Test
import org.gradle.process.CommandLineArgumentProvider

// NeoForge 1.21.1 and 1.21.3+ need an active loading mod list when bootstrapping
// blocks and feature flags. Match the headless bootstrap to the userdev loader.
// Loom flattens loader libraries, so their published junit-fml constraint is lost.
val fmlLoaderVersion = providers.provider {
    val userdev = configurations.getByName("forgeUserdev").singleFile
    ZipFile(userdev).use { archive ->
        val config = archive.getInputStream(archive.getEntry("config.json")).use {
            JsonSlurper().parse(it) as Map<*, *>
        }
        val coordinates = (config["libraries"] as List<*>).filterIsInstance<String>()
            .single { it.startsWith("net.neoforged.fancymodloader:loader:") }
        coordinates.substringAfterLast(':').substringBefore('@')
    }
}

dependencies.addProvider("testRuntimeOnly", fmlLoaderVersion.map {
    "net.neoforged.fancymodloader:junit-fml:$it"
})
// The loader's session listener uses the JUnit Platform 1.13 session store.
dependencies.add("testImplementation", dependencies.platform("org.junit:junit-bom:5.13.4"))

val javaSourceSets = extensions.getByType<JavaPluginExtension>().sourceSets
val mainSources = javaSourceSets.named("main")
val testSources = javaSourceSets.named("test")
val metadataDirectory = layout.buildDirectory.dir("generated/neoforge-unit-test-metadata")
val manifestContents = "Manifest-Version: 1.0\nFMLModType: GAMELIBRARY\n" +
    "Automatic-Module-Name: wwaypoints.tests\n\n"

val prepareNeoForgeUnitTestMetadata = tasks.register<Sync>("prepareNeoForgeUnitTestMetadata") {
    from(tasks.named("processResources")) {
        exclude("META-INF/neoforge.mods.toml", "META-INF/mods.toml", "META-INF/MANIFEST.MF")
    }
    into(metadataDirectory)
    inputs.property("manifest", manifestContents)
    outputs.dir(metadataDirectory)
    doLast {
        val manifest = metadataDirectory.get().file("META-INF/MANIFEST.MF").asFile
        manifest.parentFile.mkdirs()
        manifest.writeText(manifestContents)
    }
}

// Load real main/test classes together in FML's transforming game layer, without
// constructing the client mod during a headless unit test. Include processed
// assets in the same module so Class.getResource works; its client mods.toml is
// replaced only in this test copy by GAMELIBRARY metadata.
val testGameLibrary = files(metadataDirectory, mainSources.map { it.output.classesDirs },
    testSources.map { it.output })

// FML writes config and cache files into its working directory. Keep targets
// isolated while retaining the relative paths used by source-contract tests.
val testDirectory = layout.buildDirectory.dir("neoforge-unit-test")
val contractFixtures = rootProject.fileTree(rootProject.projectDir) {
    include("src/client/java/**")
    include("src/oneclient/kotlin/**")
    include("src/main/resources/assets/wwaypoints/lang/*.json")
    include("src/client/resources/assets/wwaypoints/textures/gui/icons/*.png")
    include("build.mixin-resources.gradle.kts")
    // The mixin manifest, which the tests that check a hook is registered read
    // beside the generator above. Without it they throw NoSuchFileException
    // here and nowhere else, because this is the only working directory that is
    // not the repository root.
    include("src/client/resources/wwaypoints.client.mixins.json")
}
val prepareNeoForgeUnitTestDirectory = tasks.register<Sync>("prepareNeoForgeUnitTestDirectory") {
    from(contractFixtures)
    into(testDirectory)
}

tasks.named<Test>("test") {
    dependsOn(prepareNeoForgeUnitTestMetadata, prepareNeoForgeUnitTestDirectory)
    workingDir = testDirectory.get().asFile
    inputs.files(contractFixtures)
    // The transforming module loader accesses MethodHandles.Lookup.IMPL_LOOKUP.
    jvmArgs("--add-opens=java.base/java.lang.invoke=ALL-UNNAMED")
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        val folders = testGameLibrary.filter { it.exists() }.files.joinToString(File.pathSeparator) {
            "wwaypoints_tests%%${it.absolutePath}"
        }
        listOf("-Dfml.modFolders=$folders")
    })
}
