import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.plugins.JavaPluginExtension

val nativeSourceSets = extensions.getByType<JavaPluginExtension>().sourceSets

val nativeRenderTestIncludes = listOf(
	"com/wwaypoints/dev/nativerender/**"
)

if (providers.gradleProperty("wwaypointsNativeRenderTest").map(String::toBoolean).getOrElse(false)) {
	val nativeRenderTest = nativeSourceSets.create("nativeRenderTest") {
		java.include("com/wwaypoints/dev/nativerender/**")
		compileClasspath += nativeSourceSets.getByName("main").output + nativeSourceSets.getByName("test").compileClasspath
		nativeSourceSets.findByName("client")?.let { compileClasspath += it.output }
	}

	tasks.named(nativeRenderTest.compileJavaTaskName) {
		dependsOn("stonecutterGenerateNativeRenderTest", "classes")
	}

	val metadataDir = layout.buildDirectory.dir("generated/native-render-test-metadata")
	val generateMetadata = tasks.register("generateNativeRenderTestMetadata") {
		outputs.dir(metadataDir)
		doLast {
			val root = metadataDir.get().asFile
			root.deleteRecursively()
			root.mkdirs()
			val loader = project.name.substringAfterLast('-')
			val entrypoint = "com.wwaypoints.dev.nativerender.NativeRenderTestEntrypoint"
			if (loader == "fabric" || loader == "quilt") {
				root.resolve("fabric.mod.json").writeText("""
					{
					  "schemaVersion": 1,
					  "id": "wwaypoints_native_render_test",
					  "version": "1.0.0",
					  "name": "wWaypoints Native Render Test",
					  "environment": "client",
					  "entrypoints": { "client": ["$entrypoint"] },
					  "depends": { "fabricloader": "*", "minecraft": "*", "wwaypoints": "*" }
					}
				""".trimIndent())
			} else {
				val descriptor = if (loader == "neoforge" && project.name.substringBeforeLast('-') >= "1.20.5")
					root.resolve("META-INF/neoforge.mods.toml") else root.resolve("META-INF/mods.toml")
				descriptor.parentFile.mkdirs()
				descriptor.writeText("""
					modLoader="javafml"
					loaderVersion="[1,)"
					license="All Rights Reserved"
					[[mods]]
					modId="wwaypoints_native_render_test"
					version="1.0.0"
					displayName="wWaypoints Native Render Test"
					displayTest="IGNORE_ALL_VERSION"
					[[dependencies.wwaypoints_native_render_test]]
					modId="wwaypoints"
					type="required"
					mandatory=true
					versionRange="[0,)"
					ordering="AFTER"
					side="CLIENT"
				""".trimIndent())
			}
		}
	}

	tasks.register<Jar>("nativeRenderTestJar") {
		group = "verification"
		description = "Packages the opt-in real-client native parity harness."
		dependsOn(nativeRenderTest.classesTaskName, generateMetadata, "processResources")
		archiveFileName.set("wwaypoints-native-render-test-${project.name}.jar")
		destinationDirectory.set(rootProject.layout.buildDirectory.dir("native-render-test/mods"))
		from(nativeRenderTest.output) { nativeRenderTestIncludes.forEach(::include) }
		from(metadataDir)
		from(requireNotNull(nativeSourceSets.getByName("main").output.resourcesDir)) { include("pack.mcmeta") }
	}
}
