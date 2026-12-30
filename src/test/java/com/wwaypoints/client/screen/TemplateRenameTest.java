package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.WaypointTemplates;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class TemplateRenameTest {
	@TempDir
	Path gameDir;

	@BeforeEach
	void setUp() {
		ModPaths.setGameDirOverrideForTests(gameDir);
		WaypointTemplates.clearNoSave();
		for (String name : List.of("Tower", "Bridge")) {
			WaypointTemplates.Template template = new WaypointTemplates.Template();
			template.name = name;
			template.anchor = new WaypointTemplates.Anchor();
			template.anchor.facing = WaypointTemplates.Facing.NORTH;
			template.group = new WaypointTemplates.Group();
			template.members = List.of(new WaypointTemplates.Member());
			assertEquals(name, WaypointTemplates.addTemplate(template));
		}
	}

	@AfterEach
	void tearDown() {
		WaypointTemplates.clearNoSave();
		ModPaths.setGameDirOverrideForTests(null);
	}

	private static List<String> names() {
		return WaypointTemplates.all().stream().map(template -> template.name).toList();
	}

	@Test
	void aTakenNameSelectsTheRenamedTemplateSoDeleteCannotHitTheOther() {
		TemplateRename rename = TemplateRename.save("Bridge", " Tower ");

		assertEquals("Tower (2)", rename.savedName());
		assertEquals("Renamed to Tower (2)", rename.notice());
		assertTrue(WaypointTemplates.deleteTemplate(rename.savedName()));
		assertEquals(List.of("Tower"), names());
	}

	@Test
	void aFreeNameIsSavedAsTypedWithoutANotice() {
		assertEquals(new TemplateRename("Castle", null), TemplateRename.save("Bridge", " Castle "));
		assertEquals(new TemplateRename("Castle", null), TemplateRename.save("Castle", "Castle"));
	}

	@Test
	void closingTheClassicEditorSavesAnOpenRenameAndEscapeCancelsIt() throws Exception {
		String editor = java.nio.file.Files.readString(
			Path.of("src/client/java/com/wwaypoints/client/screen/TemplateEditorScreen.java"));
		String close = editor.substring(editor.indexOf("private void closeScreen()"));
		int saved = close.indexOf("saveInlineRename();");
		assertTrue(saved > 0 && saved < close.indexOf("ScreenPopupHost.closeTo(parent)"));
		String cancel = editor.substring(editor.indexOf("private void cancelInlineRename()"), editor.indexOf("private void exportSelected()"));
		assertFalse(cancel.contains("saveInlineRename"));
		assertFalse(cancel.contains("TemplateRename"));
	}

	@Test
	void aBlankNameKeepsTheOldOne() {
		assertNull(TemplateRename.save("Bridge", "  "));
		assertTrue(names().contains("Bridge"));
	}
}
