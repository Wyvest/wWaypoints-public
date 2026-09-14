import groovy.json.JsonSlurper
import java.util.zip.ZipFile
import org.gradle.api.tasks.testing.Test

// FML 7-9's official JUnit listener starts through BootstrapLauncher and reads
// program arguments from a file. FML 10+ no longer uses this launch protocol.
tasks.named<Test>("test") {
    doFirst {
        val userdev = configurations.getByName("forgeUserdev").singleFile
        val config = ZipFile(userdev).use { archive ->
            archive.getInputStream(archive.getEntry("config.json")).use {
                JsonSlurper().parse(it) as Map<*, *>
            }
        }
        val junit = (config["runs"] as Map<*, *>)["junit"] as Map<*, *>
        val moduleIds = (config["modules"] as List<*>).filterIsInstance<String>()
            .map { it.split(':').take(2).joinToString(":") }.toSet()
        val moduleFiles = configurations.getByName("testRuntimeClasspath")
            .resolvedConfiguration.resolvedArtifacts.filter {
                "${it.moduleVersion.id.group}:${it.name}" in moduleIds
            }.map { it.file }
        check(moduleFiles.size == moduleIds.size) { "Missing NeoForge JUnit bootstrap modules" }
        val modulePath = moduleFiles.joinToString(File.pathSeparator) { it.absolutePath }
        jvmArgs((junit["jvmArgs"] as List<*>).filterIsInstance<String>().map {
            it.replace("{modules}", modulePath)
        })
        // Headless block/registry tests do not consume client assets.
        val args = (junit["args"] as List<*>).filterIsInstance<String>()
            .chunked(2).filter { it.first() !in setOf("--assetIndex", "--assetsDir") }.flatten()
        val argsFile = layout.buildDirectory.file("neoforge-unit-test/mainargs.txt").get().asFile
        argsFile.writeText(args.joinToString("\n", postfix = "\n"))
        systemProperty("fml.junit.argsfile", argsFile.absolutePath)
        // BootstrapLauncher must only see game libraries here. FML's userdev
        // locator separately puts Minecraft and grouped test classes in the
        // transforming game layer; exposing them twice creates split packages.
        systemProperty("legacyClassPath", configurations.getByName("forgeRuntimeLibrary").asPath)
        val properties = junit["props"] as Map<*, *>
        systemProperty("ignoreList", properties["ignoreList"] as String)
    }
}
