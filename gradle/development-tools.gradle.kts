import java.util.Properties

// Apply to launch tasks only, never resource processing, compilation or packaging.
val developmentPropertiesFile = rootProject.file("dev/client.properties")
val developmentProperties = Properties().apply {
    developmentPropertiesFile.inputStream().use { load(it) }
}

tasks.withType<JavaExec>().configureEach {
    if (name == "runClient") {
        developmentProperties.stringPropertyNames().sorted().forEach { key ->
            systemProperty(key, developmentProperties.getProperty(key))
        }
    }
}
