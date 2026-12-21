package com.wwaypoints.dev.nativerender;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import com.wwaypoints.client.compat.ClientScreenCompat;
import com.wwaypoints.client.compat.InputCompat;
import com.wwaypoints.client.compat.WidgetVisibility;
import com.wwaypoints.client.screen.ScreenPopupHost;
import com.wwaypoints.client.screen.SettingsScreen;
import com.wwaypoints.client.screen.WaypointListScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
//? if >=1.21.9
import net.minecraft.client.input.MouseButtonInfo;

import java.lang.reflect.Method;
import java.util.List;

/** Drives real waypoint-list input for single/double-click and detached-editor parity. */
public final class NativeListParityScenario {
	private static final String WAYPOINT_ID = "native-parity-stone";
	private static final Class<?>[] NO_PARAMETERS = new Class<?>[0];

	private NativeListParityScenario() {
	}

	public static WaypointListScreen open(Minecraft client) {
		if (client == null) throw new IllegalStateException("Minecraft client is unavailable");
		Waypoint waypoint = WaypointsClient.waypointManager.getById(WAYPOINT_ID);
		if (waypoint == null) throw new IllegalStateException("Native fixture waypoint is unavailable");
		WaypointsClient.getWaypointMenuNavigationForCurrentContext().resetToRoot();
		WaypointListScreen screen = new WaypointListScreen();
		client.setScreen(screen);
		return screen;
	}

	public static boolean rowReady(WaypointListScreen screen) {
		return screen != null && rowPoint(screen) != null;
	}

	public static boolean detachedButtonReady(WaypointListScreen screen) {
		if (screen == null) return false;
		Object value = NativeParityAccess.read(screen, "labelCustomizeButton");
		return value instanceof AbstractWidget button && WidgetVisibility.get(button) && button.active;
	}

	public static JsonObject singleClick(WaypointListScreen screen) {
		JsonObject result = result();
		RowPoint point = requireRowPoint(screen);
		WaypointMenuNavigation.State navigation = navigation(screen);
		String beforeCrumb = breadcrumb(navigation);
		boolean handled = clickEvent(screen, point, false);
		Waypoint selected = selected(screen);

		check(result, "list-single-click-handled", handled, true, handled);
		check(result, "list-single-click-selects-row", selected != null && WAYPOINT_ID.equals(selected.getId()),
			WAYPOINT_ID, selected != null ? selected.getId() : null);
		check(result, "list-single-click-keeps-root-scope",
			navigation.activeType() == WaypointMenuNavigation.ScopeType.ROOT,
			WaypointMenuNavigation.ScopeType.ROOT, navigation.activeType());
		String afterCrumb = breadcrumb(navigation);
		check(result, "list-single-click-keeps-breadcrumb", beforeCrumb.equals(afterCrumb), beforeCrumb, afterCrumb);
		result.add("evidence", pointEvidence(point, beforeCrumb, afterCrumb));
		return result;
	}

	public static JsonObject doubleClick(WaypointListScreen screen) {
		JsonObject result = result();
		WaypointMenuNavigation.State navigation = navigation(screen);
		String beforeCrumb = breadcrumb(navigation);
		ClickPair clicks = usesLegacyScalarClick(screen)
			? legacyDoubleClick(screen)
			: modernDoubleClick(screen);
		String afterCrumb = breadcrumb(navigation);

		check(result, "list-double-click-first-click-handled", clicks.firstHandled, true, clicks.firstHandled);
		check(result, "list-double-click-second-click-handled", clicks.secondHandled, true, clicks.secondHandled);
		check(result, "list-double-click-enters-item-scope",
			navigation.activeType() == WaypointMenuNavigation.ScopeType.ITEM && WAYPOINT_ID.equals(navigation.activeId()),
			"ITEM " + WAYPOINT_ID, navigation.activeType() + " " + navigation.activeId());
		check(result, "list-double-click-updates-breadcrumb",
			afterCrumb.equals("All Waypoints > STONE"), "All Waypoints > STONE", afterCrumb);
		JsonObject evidence = pointEvidence(clicks.point, beforeCrumb, afterCrumb);
		evidence.addProperty("dispatch", clicks.dispatch);
		result.add("evidence", evidence);
		return result;
	}

	public static JsonObject openDetachedStylist(Minecraft client, WaypointListScreen screen) {
		JsonObject result = result();
		AbstractWidget button = (AbstractWidget)NativeParityAccess.read(screen, "labelCustomizeButton");
		check(result, "list-detached-stylist-button-available",
			button != null && WidgetVisibility.get(button) && button.active, "visible and active",
			button == null ? "missing" : "visible=" + WidgetVisibility.get(button) + ", active=" + button.active);
		if (button == null || !WidgetVisibility.get(button) || !button.active) return result;

		RowPoint point = widgetPoint(screen, button);
		boolean handled = clickEvent(screen, point, false);
		Screen current = ClientScreenCompat.screen(client);
		boolean hosted = current instanceof ScreenPopupHost;
		Object popup = hosted ? NativeParityAccess.read(current, "popup") : null;
		Object detached = popup instanceof SettingsScreen
			? NativeParityAccess.read(popup, "detachedStylistWaypoint") : null;
		String detachedId = detached instanceof Waypoint waypoint ? waypoint.getId() : null;
		boolean detachedActive = popup instanceof SettingsScreen && Boolean.TRUE.equals(
			NativeParityAccess.invoke(popup, "detachedStylistActive", NO_PARAMETERS));

		check(result, "list-detached-stylist-button-input", handled, true, handled);
		check(result, "list-detached-stylist-hosted-over-list",
			hosted && ScreenPopupHost.visualParent(current) == screen, "hosted over WaypointListScreen",
			current != null ? current.getClass().getName() : null);
		check(result, "list-detached-stylist-opened", detachedActive && WAYPOINT_ID.equals(detachedId),
			WAYPOINT_ID, detachedId);
		JsonObject evidence = new JsonObject();
		evidence.addProperty("buttonX", button.getX());
		evidence.addProperty("buttonY", button.getY());
		evidence.addProperty("screenClass", current != null ? current.getClass().getName() : "");
		evidence.addProperty("popupClass", popup != null ? popup.getClass().getName() : "");
		result.add("evidence", evidence);
		return result;
	}

	private static ClickPair modernDoubleClick(WaypointListScreen screen) {
		RowPoint first = requireRowPoint(screen);
		boolean firstHandled = clickEvent(screen, first, false);
		RowPoint second = requireRowPoint(screen);
		boolean secondHandled = clickEvent(screen, second, true);
		return new ClickPair(firstHandled, secondHandled, second, "event-double-click");
	}

	private static ClickPair legacyDoubleClick(WaypointListScreen screen) {
		RowPoint first = requireRowPoint(screen);
		boolean firstHandled = scalarClick(screen, first);
		RowPoint second = requireRowPoint(screen);
		boolean secondHandled = scalarClick(screen, second);
		return new ClickPair(firstHandled, secondHandled, second, "legacy-native-tracker");
	}

	private static boolean clickEvent(WaypointListScreen screen, RowPoint point, boolean doubleClick) {
		MouseButtonEvent event = mouseEvent(point.rawX, point.rawY);
		boolean handled = InputCompat.mouseClicked(screen, event, doubleClick);
		InputCompat.mouseReleased(screen, event);
		return handled;
	}

	private static boolean scalarClick(WaypointListScreen screen, RowPoint point) {
		boolean handled = Boolean.TRUE.equals(NativeParityAccess.invoke(screen, "mouseClicked",
			new Class<?>[] {double.class, double.class, int.class}, point.rawX, point.rawY, 0));
		NativeParityAccess.invoke(screen, "mouseReleased",
			new Class<?>[] {double.class, double.class, int.class}, point.rawX, point.rawY, 0);
		return handled;
	}

	private static MouseButtonEvent mouseEvent(double x, double y) {
		//? if >=26.3 {
		/*return com.wwaypoints.client.compat.SdlInputCompat.mouseEvent(x, y, 0);
		*///?} else if >=1.21.9 {
		return new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0));
		//?} else
		//return new MouseButtonEvent(x, y, InputConstants.Type.MOUSE.getOrCreate(0));
	}

	private static boolean usesLegacyScalarClick(WaypointListScreen screen) {
		for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass()) {
			try {
				Method ignored = type.getDeclaredMethod("mouseClicked", double.class, double.class, int.class);
				return true;
			} catch (NoSuchMethodException absentHere) {
				// Search the compatibility superclass.
			}
		}
		return false;
	}

	private static RowPoint requireRowPoint(WaypointListScreen screen) {
		RowPoint point = rowPoint(screen);
		if (point == null) throw new IllegalStateException("Fixture waypoint row is not laid out");
		return point;
	}

	private static RowPoint rowPoint(WaypointListScreen screen) {
		if (screen == null) return null;
		List<?> entries = (List<?>)NativeParityAccess.read(screen, "listEntries");
		if (entries == null) return null;
		double logicalX = integer(screen, "listLeft") + integer(screen, "listWidth") * 0.5;
		int top = integer(screen, "listTop");
		int bottom = top + integer(screen, "listHeight");
		// Query the screen's actual reverse-order hit test. During reveal/scale animation,
		// clipped row ranges can overlap and a later painted row owns the shared pixels.
		for (double logicalY = top + 0.5; logicalY < bottom; logicalY += 1.0) {
			Object hit = NativeParityAccess.invoke(screen, "entryAt",
				new Class<?>[] {double.class, double.class}, logicalX, logicalY);
			Object value = hit != null ? NativeParityAccess.read(hit, "waypoint") : null;
			if (value instanceof Waypoint waypoint && WAYPOINT_ID.equals(waypoint.getId())) {
				return scaledPoint(screen, logicalX, logicalY, entries.indexOf(hit));
			}
		}
		return null;
	}

	private static RowPoint widgetPoint(WaypointListScreen screen, AbstractWidget widget) {
		double logicalX = widget.getX() + Math.max(1, widget.getWidth()) * 0.5;
		double logicalY = widget.getY() + Math.max(1, widget.getHeight()) * 0.5;
		return scaledPoint(screen, logicalX, logicalY, -1);
	}

	private static RowPoint scaledPoint(WaypointListScreen screen, double logicalX, double logicalY, int rowIndex) {
		double scale = ((Number)NativeParityAccess.read(screen, "screenScale")).doubleValue();
		return new RowPoint(rowIndex, logicalX, logicalY, logicalX * scale, logicalY * scale, scale);
	}

	private static Waypoint selected(WaypointListScreen screen) {
		Object selected = NativeParityAccess.read(screen, "selected");
		return selected instanceof Waypoint waypoint ? waypoint : null;
	}

	private static WaypointMenuNavigation.State navigation(WaypointListScreen screen) {
		Object navigation = NativeParityAccess.invoke(screen, "nav", NO_PARAMETERS);
		if (!(navigation instanceof WaypointMenuNavigation.State state)) {
			throw new IllegalStateException("Waypoint navigation state is unavailable");
		}
		return state;
	}

	private static String breadcrumb(WaypointMenuNavigation.State navigation) {
		try {
			Class<?> displayText = Class.forName("com.wwaypoints.client.screen.WaypointListDisplayText", false,
				WaypointsClient.class.getClassLoader());
			return String.valueOf(NativeParityAccess.invoke(displayText, "navigationCrumbText",
				new Class<?>[] {WaypointMenuNavigation.State.class, WaypointManager.class},
				navigation, WaypointsClient.waypointManager));
		} catch (ClassNotFoundException failure) {
			throw new IllegalStateException("Waypoint breadcrumb formatter is unavailable", failure);
		}
	}

	private static JsonObject pointEvidence(RowPoint point, String beforeCrumb, String afterCrumb) {
		JsonObject evidence = new JsonObject();
		evidence.addProperty("rowIndex", point.rowIndex);
		evidence.addProperty("logicalX", point.logicalX);
		evidence.addProperty("logicalY", point.logicalY);
		evidence.addProperty("rawX", point.rawX);
		evidence.addProperty("rawY", point.rawY);
		evidence.addProperty("screenScale", point.scale);
		evidence.addProperty("beforeBreadcrumb", beforeCrumb);
		evidence.addProperty("afterBreadcrumb", afterCrumb);
		return evidence;
	}

	private static JsonObject result() {
		JsonObject result = new JsonObject();
		result.add("assertions", new JsonArray());
		return result;
	}

	private static void check(JsonObject result, String id, boolean success, Object expected, Object actual) {
		JsonObject assertion = new JsonObject();
		assertion.addProperty("id", id);
		assertion.addProperty("success", success);
		assertion.addProperty("expected", String.valueOf(expected));
		assertion.addProperty("actual", String.valueOf(actual));
		result.getAsJsonArray("assertions").add(assertion);
	}

	private static int integer(Object owner, String name) {
		return ((Number)NativeParityAccess.read(owner, name)).intValue();
	}

	private record RowPoint(int rowIndex, double logicalX, double logicalY, double rawX, double rawY,
		double scale) {
	}

	private record ClickPair(boolean firstHandled, boolean secondHandled, RowPoint point, String dispatch) {
	}
}
