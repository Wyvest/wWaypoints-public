import java.util.Properties

// Optional local launch settings. Applied to launch tasks only, never to resource processing,
// compilation or packaging.
val developmentPropertiesFile = rootProject.file("dev/client.properties")
val developmentProperties = Properties().apply {
    if (developmentPropertiesFile.isFile) developmentPropertiesFile.inputStream().use { load(it) }
}

tasks.withType<JavaExec>().configureEach {
    if (name == "runClient") {
        developmentProperties.stringPropertyNames().sorted().forEach { key ->
            systemProperty(key, developmentProperties.getProperty(key))
        }
    }
}
