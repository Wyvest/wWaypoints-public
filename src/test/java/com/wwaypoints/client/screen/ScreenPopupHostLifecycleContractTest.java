package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScreenPopupHostLifecycleContractTest {
	private static final Path HOST = Path.of(
		"src/client/java/com/wwaypoints/client/screen/ScreenPopupHost.java");

	@Test
	void hostedPopupUsesFullScreenInitializationBeforeWidgetLayout() throws IOException {
		String source = Files.readString(HOST);

		assertTrue(source.contains("popup.init(width, height);"));
		assertTrue(source.contains("//popup.init(minecraft, width, height);"));
		assertFalse(source.contains("popup.resize(width, height);"));
		assertFalse(source.contains("//popup.resize(minecraft, width, height);"));
	}

	@Test
	void resizingUpdatesTheVisibleParentChainBeforeRebuildingThePopup() throws IOException {
		String source = Files.readString(HOST);
		int modernResize = source.indexOf("public void resize(int width, int height)");
		int modernParent = source.indexOf("parent.resize(width, height);", modernResize);
		int modernHost = source.indexOf("super.resize(width, height);", modernResize);
		assertTrue(modernResize >= 0 && modernParent > modernResize && modernHost > modernParent);

		int legacyResize = source.indexOf("public void resize(Minecraft minecraft, int width, int height)");
		int legacyParent = source.indexOf("parent.resize(minecraft, width, height);", legacyResize);
		int legacyHost = source.indexOf("super.resize(minecraft, width, height);", legacyResize);
		assertTrue(legacyResize >= 0 && legacyParent > legacyResize && legacyHost > legacyParent);
		String resizeMethods = source.substring(modernResize, legacyHost);
		assertFalse(resizeMethods.contains(".added()"));
		assertFalse(resizeMethods.contains(".removed()"));
	}

	@Test
	void hostedPopupReceivesScreenAttachmentLifecycle() throws IOException {
		String source = Files.readString(HOST);

		assertTrue(source.contains("popup != null && !popupAttached"));
		assertTrue(source.contains("popupAttached && !isOpeningOver(popup)"));
		int added = source.indexOf("popup.added();");
		int attached = source.indexOf("popupAttached = true;", added);
		int removed = source.indexOf("popup.removed();");
		int detached = source.indexOf("popupAttached = false;", removed);
		assertTrue(added >= 0 && added < attached);
		assertTrue(removed >= 0 && removed < detached);
	}

	@Test
	void droppedFilesReachTheHostedPopupOnceAndNeverItsParent() throws IOException {
		String source = Files.readString(HOST);
		int start = source.indexOf("public void onFilesDrop(List<Path> paths) {");
		assertTrue(start >= 0, "A hosted icon picker never hears about dropped files");
		String method = source.substring(start, source.indexOf("@Override", start));
		assertTrue(method.contains("popup.onFilesDrop(paths);"));
		assertEquals(source.indexOf(".onFilesDrop("), source.lastIndexOf(".onFilesDrop("));
		assertFalse(method.contains("parent"));
	}

	@Test
	void popupStartsAnIndependentDepthLayerAfterItsParentAndBeforeItsBackdrop() throws IOException {
		String source = Files.readString(HOST);
		int parent = source.indexOf("GuiCompat.renderScreen(parent,");
		int overlay = source.indexOf("GuiCompat.beginOverlay(graphics);");
		int backdrop = source.indexOf("graphics.fill(0, 0, width, height, UiTheme.OVERLAY_DIM);");
		int popup = source.indexOf("renderHostedContent(popup, graphics, mouseX, mouseY, delta);", backdrop);
		assertTrue(parent >= 0 && parent < overlay && overlay < backdrop && backdrop < popup);
		int helper = source.indexOf("public static void renderHostedContent(");
		int enableHosted = source.indexOf("renderingHostedPopup = true;", helper);
		int drawContent = source.indexOf("GuiCompat.renderScreen(popup,", helper);
		int restoreHosted = source.indexOf("renderingHostedPopup = previous;", helper);
		assertTrue(helper >= 0 && helper < enableHosted && enableHosted < drawContent && drawContent < restoreHosted);
		String compatibility = Files.readString(Path.of(
			"src/client/java/com/wwaypoints/client/compat/GuiCompat.java"));
		int flush = compatibility.indexOf("graphics.flush();");
		assertTrue(flush >= 0 && flush < compatibility.indexOf("clearDepthTexture(depth, 1.0)"));
		assertTrue(flush < compatibility.indexOf("GL_DEPTH_BUFFER_BIT"));
	}
}
