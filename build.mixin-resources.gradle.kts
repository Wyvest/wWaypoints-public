import org.gradle.language.jvm.tasks.ProcessResources

val generatedMixinMinecraftVersion = project.name.substringBeforeLast('-')
val generatedMixinLoader = project.name.substringAfterLast('-')
val generatedMixinCompatibilityLevel = when {
	compareVersion(generatedMixinMinecraftVersion, "26.1") >= 0 -> "JAVA_25"
	generatedMixinMinecraftVersion.startsWith("1.20")
		&& compareVersion(generatedMixinMinecraftVersion, "1.20.5") < 0 -> "JAVA_17"
	else -> "JAVA_21"
}

fun parsedVersion(value: String): List<Int> = value.split('.').map { it.toIntOrNull() ?: 0 }
fun compareVersion(left: String, right: String): Int {
	val a = parsedVersion(left)
	val b = parsedVersion(right)
	for (index in 0 until maxOf(a.size, b.size)) {
		val result = (a.getOrElse(index) { 0 }).compareTo(b.getOrElse(index) { 0 })
		if (result != 0) return result
	}
	return 0
}

tasks.named<ProcessResources>("processResources") {
	inputs.property("generatedMixinMinecraftVersion", generatedMixinMinecraftVersion)
	inputs.property("generatedMixinLoader", generatedMixinLoader)
	inputs.property("activityReleaseVersion", project.property("mod.version"))
	doLast {
		// A unique resource avoids looking up another mod's metadata on a shared classloader.
		val releaseFile = destinationDir.resolve("assets/wwaypoints/release-version.txt")
		releaseFile.parentFile.mkdirs()
		releaseFile.writeText(project.property("mod.version").toString())
		val mixins = mutableListOf(
			"AbstractWidgetAccessor",
			"BiomeManagerAccessor",
			"BitmapProviderGlyphAccessor",
			"ChatListenerCoordsMixin",
			"HopliteCaptureCommandsMixin",
			"HopliteMenuScanMixin",
			"BlockItemInvoker",
			"ClientPacketListenerSignGuiMixin",
			"EditBoxAccessor",
			"GameRendererAccessor",
			"KeyMappingCompareToMixin",
			"KeyboardInputToggleSneakMixin",
			"LocalPlayerToggleSneakMixin",
			"MinecraftToggleSneakUseItemMixin",
			"OptionsKeyMappingsAccessor",
			"PlayerToggleSneakSecondaryUseMixin"
		)
		if (compareVersion(generatedMixinMinecraftVersion, "1.20.5") >= 0) {
			mixins += listOf(
				"FontManagerAccessor",
				"FontSetAccessor",
				"MinecraftFontManagerAccessor"
			)
		}
		if (compareVersion(generatedMixinMinecraftVersion, "1.21.10") >= 0) {
			mixins += "ToggleKeyMappingMixin"
		}

		if (compareVersion(generatedMixinMinecraftVersion, "1.21.2") >= 0) {
			mixins += "ClientInputAccessor"
		}
		if (compareVersion(generatedMixinMinecraftVersion, "1.21.4") < 0) {
			mixins += "GuiGraphicsScissorMixin"
		}
		if (compareVersion(generatedMixinMinecraftVersion, "1.21.6") >= 0) {
			mixins += "GameRendererPostCompositeFillMixin"
		}
		if (compareVersion(generatedMixinMinecraftVersion, "1.21.6") >= 0
			&& compareVersion(generatedMixinMinecraftVersion, "26") < 0) {
			mixins += listOf(
				"GuiGraphicsAccessor",
				"GuiHiddenPotionEffectsMixin",
				"GuiRendererItemAtlasSizeMixin",
				"GuiRendererItemAlphaMixin"
			)
		}
		if (compareVersion(generatedMixinMinecraftVersion, "26.1") >= 0) {
			mixins += "GuiWaypointOverlayMixin"
		}
		if (compareVersion(generatedMixinMinecraftVersion, "1.21.5") < 0) {
			mixins += "LegacyRenderStateShardAccessor"
			if (generatedMixinLoader == "fabric" || generatedMixinLoader == "quilt") {
				mixins += "LegacyRenderTypeInvoker"
			}
		}
		if (generatedMixinMinecraftVersion == "1.21.9"
			&& (generatedMixinLoader == "fabric" || generatedMixinLoader == "quilt")) {
			mixins += "LevelRendererWorldRenderMixin"
		}
		if (compareVersion(generatedMixinMinecraftVersion, "1.21.11") >= 0) {
			mixins += listOf(
				"RenderSetupAccessor",
				"RenderSetupTextureBindingAccessor",
				"RenderTypeAccessor",
				"RenderTypeInvoker"
			)
		}

		val entries = mixins.distinct().joinToString(",\n") { "    \"$it\"" }
		val generated = """{
  "required": true,
  "package": "com.wwaypoints.client.mixin",
  "compatibilityLevel": "$generatedMixinCompatibilityLevel",
  "client": [
$entries
  ],
  "injectors": {
    "defaultRequire": 1
  }
}
"""
		destinationDir.resolve("wwaypoints.client.mixins.json").writeText(generated)
	}
}
