package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointTemplates;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemplateImportExportServiceTest {
	@TempDir
	Path gameDir;

	@BeforeEach
	void setUp() {
		ModPaths.setGameDirOverrideForTests(gameDir);
		WaypointTemplates.clearNoSave();
	}

	@AfterEach
	void tearDown() {
		WaypointTemplates.clearNoSave();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void importsExportedTemplateWithUniqueNameAndStorageCompatibleDefaults() throws Exception {
		WaypointTemplates.Template template = sampleTemplate("Tower");
		String json = TemplateImportExportService.buildTemplateExportJson(template);
		Path file = gameDir.resolve("Tower.wtemplate");
		Files.writeString(file, json);

		String first = TemplateImportExportService.importTemplateFile(file);
		String second = TemplateImportExportService.importTemplateFile(file);

		assertEquals("Tower", first);
		assertEquals("Tower (2)", second);
		List<WaypointTemplates.Template> imported = WaypointTemplates.all();
		assertEquals(2, imported.size());
		assertEquals(Waypoint.DisplayMode.BOTH, imported.get(0).group.displayMode);
		assertEquals(Waypoint.DisplayMode.BOTH, imported.get(0).members.get(0).displayMode);
	}

	@Test
	void anImportThatCannotBeSavedFailsAndLeavesTheLibraryAlone() throws Exception {
		Path file = gameDir.resolve("Tower.wtemplate");
		Files.writeString(file, TemplateImportExportService.buildTemplateExportJson(sampleTemplate("Tower")));
		assertEquals("Tower", TemplateImportExportService.importTemplateFile(file));
		// A folder with a file in it cannot be replaced by the library on any system.
		Path library = ModPaths.configDir().resolve("wwaypoints_templates.json");
		Files.delete(library);
		Path obstacle = Files.createDirectories(library.resolve("in-the-way"));

		assertNull(TemplateImportExportService.importTemplateFile(file));
		assertEquals(List.of("Tower"), WaypointTemplates.all().stream().map(template -> template.name).toList());

		Files.delete(obstacle);
		Files.delete(library);
		assertEquals("Tower (2)", TemplateImportExportService.importTemplateFile(file));
		WaypointTemplates.load();
		assertEquals(List.of("Tower", "Tower (2)"), WaypointTemplates.all().stream().map(template -> template.name).toList());
	}

	@Test
	void rejectsNonTemplateExportFiles() throws Exception {
		Path file = gameDir.resolve("bad.wtemplate");
		Files.writeString(file, """
			{
			  "format": "wwaypoints.labelPreset",
			  "formatVersion": 1
			}
			""");

		assertNull(TemplateImportExportService.importTemplateFile(file));
		assertTrue(WaypointTemplates.all().isEmpty());
	}

	@Test
	void defaultTemplateExportFileNameSanitizesFileName() {
		WaypointTemplates.Template template = sampleTemplate("Bad:/Name");

		assertEquals("Bad__Name.wtemplate", TemplateImportExportService.defaultTemplateExportFileName(template));
	}

	private static WaypointTemplates.Template sampleTemplate(String name) {
		WaypointTemplates.Template template = new WaypointTemplates.Template();
		template.name = name;
		template.anchor = new WaypointTemplates.Anchor();
		template.anchor.facing = WaypointTemplates.Facing.NORTH;
		template.group = new WaypointTemplates.Group();
		template.group.colorRgb = 0x336699;
		template.group.hueDeg = 210.0F;
		template.group.saturation = 0.6F;
		template.group.value = 0.6F;
		template.group.iconId = "minecraft:stone";
		template.group.labelType = Waypoint.LabelType.INITIAL;

		WaypointTemplates.Member member = new WaypointTemplates.Member();
		member.dx = 1;
		member.dy = 2;
		member.dz = 3;
		member.name = "Member";
		member.type = Waypoint.Type.NORMAL;
		member.colorRgb = 0x112233;
		member.iconId = "minecraft:grass_block";
		member.labelType = Waypoint.LabelType.INITIAL;
		template.members = List.of(member);
		assertNotNull(template);
		return template;
	}
}
