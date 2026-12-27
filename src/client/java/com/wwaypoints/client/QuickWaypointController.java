package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.wwaypoints.client.screen.WaypointUndoHistoryStore;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

public final class QuickWaypointController {
	public interface Context {
		WaypointManager waypointManager();
		ModConfig config();
		KeyMapping createWaypointKey();
		String foldedContextKeyForCurrent();
		String defaultIconId();
		boolean allowsWaypointInWaypointMenuNavigationScope(String waypointId);
		int pickNewWaypointColor(Waypoint.Type type);
		void initializeNewWaypoint(BlockPos pos, Waypoint waypoint);
		void placeNewUserWaypointInParty(Waypoint waypoint);
		void saveWaypoints();
		void notifyWaypointsChanged();
		void notifyWaypointMenuNavigationChangedIfOpen();
		Logger logger();
	}

	enum TapResult {
		NONE,
		CREATED_NORMAL,
		REMOVED_NORMAL,
		RESTORED_NORMAL,
		ADDED_TO_CLUMP,
		MOVED_INTO_CLUMP,
		REMOVED_FROM_CLUMP,
		LOCKED
	}

	private static final int[][] NEIGHBOR_OFFSETS_6 = new int[][] {
		{0, 0, -1},
		{0, 0, 1},
		{-1, 0, 0},
		{1, 0, 0},
		{0, -1, 0},
		{0, 1, 0}
	};

	private final Context context;
	private BooleanSupplier pressOwner;
	private boolean waitForRelease;
	private final BlockPos.MutableBlockPos tmpQuickPos = new BlockPos.MutableBlockPos();
	private final BlockPos.MutableBlockPos tmpQuickNeighbor = new BlockPos.MutableBlockPos();
	private boolean down;
	private long pressedAtMs;
	private boolean pressSneaking;
	private boolean held;
	private long hoverPosLong;
	private boolean hoverValid;
	private boolean hoverRemovalOnly;
	/** This press is used up: moving the cursor must not start painting. */
	private boolean removalOnlyPress;
	private long lastPaintPosLong;
	private boolean hasLastPaintPos;
	private boolean paintSubtractMode;
	private boolean paintSubtractSinglesOnly;
	private String paintClumpId;
	private boolean paintOwnClump;
	private boolean paintDirty;
	private long paintChangeCount;
	private QuickCreateNavigationService.QuickCreateContainer paintContainer;
	private boolean paintAllowClumpInteraction;
	private boolean tapPerformed;
	private long tapPosLong;
	private TapResult tapResult = TapResult.NONE;
	private String pressCreatedId;

	public QuickWaypointController(Context context) {
		this.context = context;
	}

	public void tick(Minecraft client) {
		KeyMapping createWaypointKey = context.createWaypointKey();
		if (createWaypointKey == null) {
			return;
		}
		if (createWaypointKey.isUnbound()) {
			if (!cancelStalePress(false) && down) {
				finishPress(client);
			}
			return;
		}
		boolean clicked = KeybindModifierGuard.drainClicks(createWaypointKey, KeybindModifierGuard.Action.QUICK_CREATE);
		boolean pressed = createWaypointKey.isDown() || isBoundKeyPhysicallyDown(createWaypointKey, client);
		if (cancelStalePress(pressed)) return;
		if (pressed && !KeybindModifierGuard.blocksQuickCreate(createWaypointKey)) {
			if (!down) {
				beginPress(client);
			} else {
				continuePress(client);
			}
		} else if (down) {
			finishPress(client);
		} else if (clicked) {
			// A complete press/release can occur between client ticks. Preserve it as a tap.
			beginPress(client);
			finishPress(client);
		}
	}

	// The transfer has already saved the old manager. Discard its tap/paint state and
	// consume the rest of this press so a held key cannot edit the destination.
	boolean cancelStalePress(boolean keyDown) {
		if (!waitForRelease && (pressOwner == null || pressOwner.getAsBoolean())) return false;
		resetHoldState();
		waitForRelease = keyDown;
		return true;
	}

	private static boolean isBoundKeyPhysicallyDown(KeyMapping keyMapping, Minecraft client) {
		if (keyMapping == null || client == null || client.getWindow() == null || com.wwaypoints.client.compat.ClientScreenCompat.screen(client) != null || !client.isWindowActive()) {
			return false;
		}
		try {
			InputConstants.Key key = InputConstants.getKey(keyMapping.saveString());
			if (key == null || key.getValue() == GLFW.GLFW_KEY_UNKNOWN) {
				return false;
			}
			if (key.getType() == InputConstants.Type.KEYSYM) {
				// Some client wrappers briefly clear KeyMapping#isDown while the GLFW key is still held.
				return InputConstants.isKeyDown(client.getWindow(), key.getValue());
			}
			if (key.getType() == InputConstants.Type.MOUSE) {
				return GLFW.glfwGetMouseButton(client.getWindow().handle(), key.getValue()) == GLFW.GLFW_PRESS;
			}
		} catch (Throwable ignored) {
			// Keep vanilla KeyMapping state as the fallback for unsupported input types/clients.
		}
		return false;
	}

	private void beginPress(Minecraft client) {
		pressOwner = WaypointUndoHistoryStore.currentSaveGuard();
		pressedAtMs = System.currentTimeMillis();
		down = true;
		pressSneaking = isSneaking(client);
		held = false;
		hoverValid = false;
		hasLastPaintPos = false;
		paintSubtractMode = false;
		paintSubtractSinglesOnly = false;
		paintClumpId = null;
		paintOwnClump = false;
		paintDirty = false;
		tapPerformed = false;
		removalOnlyPress = false;
		tapPosLong = 0L;
		tapResult = TapResult.NONE;
		pressCreatedId = null;
		tickHover(client);
		if (hoverValid) {
			handleInitialHover(client);
		}
	}

	private void handleInitialHover(Minecraft client) {
		BlockPos hoverPos = blockPosFromLong(hoverPosLong);
		if (hoverRemovalOnly) {
			removalOnlyPress = true;
			tapResult = safeHandleTap(client, hoverPos);
			tapPerformed = true;
			tapPosLong = hoverPosLong;
			return;
		}
		WaypointManager waypointManager = context.waypointManager();
		Waypoint clumpAt = hoverPos != null && waypointManager != null ? waypointManager.getClumpAt(hoverPos) : null;
		if (clumpAt != null
			&& clumpAt.getType() == Waypoint.Type.CLUMP
			&& !isProtected(clumpAt)
			&& waypointManager.isClumpOpen(clumpAt.getId())) {
			// Holding on an open clump should immediately enter subtract paint mode (no tap-toggle).
			tapPerformed = true;
			tapPosLong = hoverPosLong;
			tapResult = TapResult.NONE;
			enterPaintMode(client, false, false);
			return;
		}
		if (client == null || client.player == null) {
			return;
		}
		tapResult = safeHandleTap(client, hoverPos);
		tapPerformed = true;
		tapPosLong = hoverPosLong;
	}

	private void continuePress(Minecraft client) {
		tickHover(client);
		if (!tapPerformed && hoverValid) {
			tapResult = safeHandleTap(client, blockPosFromLong(hoverPosLong));
			tapPerformed = true;
			tapPosLong = hoverPosLong;
		}

		if (!held) {
			maybeEnterPaintModeOnMove(client);
		}

		if (held) {
			tickPaintSession(client);
		}
		if (System.currentTimeMillis() - pressedAtMs > 15000L) {
			safeFinishHoldSession(client);
			resetHoldState();
			// The key is still down; without this the next tick would count it as a new tap.
			waitForRelease = true;
		}
	}

	private void maybeEnterPaintModeOnMove(Minecraft client) {
		// Removing a floating target consumes this press, even after the block behind becomes visible.
		if (removalOnlyPress) return;
		// Holding becomes paint mode once the cursor moves to another block after the initial tap.
		if (!shouldEnterPaintMode(tapPerformed, hoverValid, hoverPosLong, tapPosLong, pressSneaking, isSneaking(client))) {
			return;
		}
		boolean forceAdd = tapResult == TapResult.CREATED_NORMAL
			|| tapResult == TapResult.RESTORED_NORMAL
			|| tapResult == TapResult.ADDED_TO_CLUMP
			|| tapResult == TapResult.MOVED_INTO_CLUMP;
		enterPaintMode(client, forceAdd, true);
	}

	static boolean shouldEnterPaintMode(
		boolean tapPerformed,
		boolean hoverValid,
		long hoverPosLong,
		long tapPosLong,
		boolean pressSneaking,
		boolean currentSneaking
	) {
		return tapPerformed
			&& hoverValid
			&& hoverPosLong != tapPosLong
			&& pressSneaking == currentSneaking;
	}

	private static boolean isSneaking(Minecraft client) {
		return client != null && client.player != null && client.player.isShiftKeyDown();
	}

	private void finishPress(Minecraft client) {
		tickHover(client);
		if (!held) {
			// Fallback for very quick taps where consumeClick/down state started and ended within one tick.
			if (!tapPerformed && hoverValid) {
				safeHandleTap(client, blockPosFromLong(hoverPosLong));
			}
		} else {
			safeFinishHoldSession(client);
		}
		resetHoldState();
	}

	private void resetHoldState() {
		pressOwner = null;
		down = false;
		pressedAtMs = 0L;
		pressSneaking = false;
		held = false;
		hoverPosLong = 0L;
		hoverValid = false;
		lastPaintPosLong = 0L;
		hasLastPaintPos = false;
		paintSubtractMode = false;
		paintSubtractSinglesOnly = false;
		paintClumpId = null;
		paintOwnClump = false;
		paintDirty = false;
		tapPerformed = false;
		tapPosLong = 0L;
		tapResult = TapResult.NONE;
		pressCreatedId = null;
	}

	private static BlockPos blockPosFromLong(long packed) {
		return new BlockPos(BlockPos.getX(packed), BlockPos.getY(packed), BlockPos.getZ(packed));
	}

	private Waypoint getSingleAdjacentOpenClumpFast(BlockPos.MutableBlockPos pos) {
		if (pos == null) {
			return null;
		}
		String foundId = null;
		Waypoint found = null;

		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();

		for (int[] o : NEIGHBOR_OFFSETS_6) {
			tmpQuickNeighbor.set(x + o[0], y + o[1], z + o[2]);
			Waypoint w = context.waypointManager().getWaypointAt(tmpQuickNeighbor);
			if (w == null || w.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			if (!context.waypointManager().isClumpOpen(w.getId())) {
				continue;
			}
			if (foundId == null) {
				foundId = w.getId();
				found = w;
			} else if (!foundId.equals(w.getId())) {
				return null;
			}
		}
		return found;
	}

	private void tickHover(Minecraft client) {
		hoverRemovalOnly = false;
		if (!held && !tapPerformed) {
			BlockPos floating = WaypointTargetingService.resolveFloatingRemovalPos(client,
				context.waypointManager(), this::allowsFloatingRemoval);
			if (floating != null) {
				hoverPosLong = floating.asLong();
				hoverValid = true;
				hoverRemovalOnly = true;
				return;
			}
		}
		boolean requireTargetWhenSneaking = held;
		long packed = WaypointTargetingService.resolveQuickWaypointHoverPosLong(client, requireTargetWhenSneaking);
		if (packed == Long.MIN_VALUE) {
			hoverValid = false;
			return;
		}
		hoverPosLong = packed;
		hoverValid = true;
	}

	private TapResult handleTap(Minecraft client, BlockPos pos) {
		WaypointManager waypointManager = context.waypointManager();
		if (client == null || client.player == null || client.level == null) {
			if (client != null && client.gui != null && client.gui.getChat() != null) {
				com.wwaypoints.client.compat.ClientMessageCompat.chat(client, Component.literal("wWaypoints: Join a world first."));
			}
			return TapResult.NONE;
		}
		if (pos == null) {
			return TapResult.NONE;
		}
		if (hoverRemovalOnly) {
			removalOnlyPress = true;
			if (isProtected(waypointManager.getWaypointAt(pos))) return showLocked(client);
			if (FloatingWaypointRemoval.remove(waypointManager, pos, this::allowsFloatingRemoval)) {
				context.saveWaypoints();
			}
			return TapResult.NONE;
		}

		WaypointMenuNavigation.State nav = WaypointMenuContextService.peekNavigation(context.foldedContextKeyForCurrent());
		QuickCreateNavigationService.QuickCreateContainer container = resolveQuickCreateContainer(nav);
		boolean allowClumpInteraction = nav == null || nav.stack().isEmpty() || nav.activeType() != WaypointMenuNavigation.ScopeType.ITEM;

		Waypoint existing = waypointManager.getWaypointAt(pos);
		if (existing != null) {
			if (!context.allowsWaypointInWaypointMenuNavigationScope(existing.getId())) {
				return TapResult.NONE;
			}
			if (isProtected(existing)) {
				return showLocked(client);
			}
			if (existing.getType() == Waypoint.Type.CLUMP) {
				if (waypointManager.isClumpOpen(existing.getId())) {
					ClumpData.Member removed = waypointManager.removeMemberFromClump(existing.getId(), pos);
					if (removed != null) {
						ClumpData data = waypointManager.getClumpData(existing.getId());
						if (data == null || data.size() == 0) {
							waypointManager.removeWaypoint(existing);
						}
						context.saveWaypoints();
						return TapResult.REMOVED_FROM_CLUMP;
					}
				}
				return TapResult.NONE;
			}
			if (existing.getType() == Waypoint.Type.NORMAL) {
				TapResult result = tapNormal(existing, pos, allowClumpInteraction);
				return result == TapResult.LOCKED ? showLocked(client) : result;
			}
			return TapResult.NONE;
		}

		Waypoint openClump = waypointManager.getSingleAdjacentOpenClump(pos);
		if (openClump != null && (!allowClumpInteraction || !context.allowsWaypointInWaypointMenuNavigationScope(openClump.getId()))) {
			openClump = null;
		}
		if (openClump != null) {
			if (isProtected(openClump)) {
				return showLocked(client);
			}
			waypointManager.addMemberToClump(openClump, pos, "");
			context.saveWaypoints();
			return TapResult.ADDED_TO_CLUMP;
		}

		Waypoint created = waypointManager.createWaypoint(pos, "", context.pickNewWaypointColor(Waypoint.Type.NORMAL), context.defaultIconId(), false, Waypoint.Type.NORMAL);
		pressCreatedId = created.getId();
		context.initializeNewWaypoint(pos, created);
		applyQuickCreateContainerToWaypoint(created, container);
		context.placeNewUserWaypointInParty(created);
		container = actualContainerForWaypoint(created);
		boolean exitedDeaths = resetWaypointMenuNavigationIfDeathsFolderActive(nav);
		boolean navChanged = navigateToContainerAfterQuickCreateIfNeeded(nav, container);
		context.saveWaypoints();
		if (exitedDeaths || navChanged) {
			context.notifyWaypointMenuNavigationChangedIfOpen();
		}
		return TapResult.CREATED_NORMAL;
	}

	TapResult tapNormal(Waypoint existing, BlockPos pos, boolean allowClumpInteraction) {
		WaypointManager waypointManager = context.waypointManager();
		Waypoint openClump = waypointManager.getSingleAdjacentOpenClump(pos);
		if (openClump != null && (!allowClumpInteraction || !context.allowsWaypointInWaypointMenuNavigationScope(openClump.getId()))) {
			openClump = null;
		}
		if (openClump != null && isProtected(openClump)) {
			if (!openClump.isLocked()) {
				// The tap meant to move this waypoint into the clump. Dragging on must not erase it either.
				removalOnlyPress = true;
				return TapResult.LOCKED;
			}
			openClump = null;
		}
		String name = existing.getName() != null ? existing.getName() : "";
		waypointManager.removeWaypoint(existing);
		if (openClump != null) waypointManager.addMemberToClump(openClump, pos, name);
		context.saveWaypoints();
		return openClump != null ? TapResult.MOVED_INTO_CLUMP : TapResult.REMOVED_NORMAL;
	}

	/** Honors folder and group locks, except for what this press itself just created there. */
	private boolean isProtected(Waypoint waypoint) {
		if (waypoint == null) return false;
		return waypoint.getId().equals(pressCreatedId) ? waypoint.isLocked()
			: context.waypointManager().isLockedIncludingContainers(waypoint);
	}

	private static TapResult showLocked(Minecraft client) {
		if (client.gui != null && client.gui.getChat() != null) {
			com.wwaypoints.client.compat.ClientMessageCompat.chat(client, Component.literal("wWaypoints: Waypoint is locked."));
		}
		return TapResult.LOCKED;
	}

	private boolean allowsFloatingRemoval(Waypoint waypoint) {
		WaypointMenuNavigation.State nav = WaypointMenuContextService.peekNavigation(context.foldedContextKeyForCurrent());
		return context.allowsWaypointInWaypointMenuNavigationScope(waypoint.getId())
			&& !context.waypointManager().isHiddenIncludingGroup(waypoint, nav);
	}

	private boolean resetWaypointMenuNavigationIfDeathsFolderActive(WaypointMenuNavigation.State nav) {
		return QuickCreateNavigationService.resetIfDeathsFolderActive(nav, context.waypointManager());
	}

	private boolean navigateToContainerAfterQuickCreateIfNeeded(WaypointMenuNavigation.State nav, QuickCreateNavigationService.QuickCreateContainer container) {
		return QuickCreateNavigationService.navigateToContainerAfterQuickCreate(nav, container, context.waypointManager());
	}

	private QuickCreateNavigationService.QuickCreateContainer resolveQuickCreateContainer(WaypointMenuNavigation.State nav) {
		return QuickCreateNavigationService.resolveContainer(nav, context.waypointManager());
	}

	private void applyQuickCreateContainerToWaypoint(Waypoint created, QuickCreateNavigationService.QuickCreateContainer container) {
		QuickCreateNavigationService.applyContainerToWaypoint(created, container, context.waypointManager());
	}

	private QuickCreateNavigationService.QuickCreateContainer actualContainerForWaypoint(Waypoint waypoint) {
		WaypointManager manager = context.waypointManager();
		String groupId = waypoint != null ? manager.getGroupIdForWaypoint(waypoint.getId()) : null;
		String folderId = groupId == null && waypoint != null ? manager.getFolderIdForWaypoint(waypoint.getId()) : null;
		return new QuickCreateNavigationService.QuickCreateContainer(folderId, groupId);
	}

	private void finishHoldSession(Minecraft client) {
		finishPaintSession();
	}

	private TapResult safeHandleTap(Minecraft client, BlockPos pos) {
		try {
			return handleTap(client, pos);
		} catch (Throwable t) {
			context.logger().error("Quick waypoint tap failed", t);
			if (client != null && client.gui != null && client.gui.getChat() != null) {
				com.wwaypoints.client.compat.ClientMessageCompat.chat(client, Component.literal("wWaypoints: Quick create failed. Reopen the client and try again."));
			}
			return TapResult.NONE;
		}
	}

	private void safeFinishHoldSession(Minecraft client) {
		try {
			finishHoldSession(client);
		} catch (Throwable t) {
			context.logger().error("Quick waypoint hold session finish failed", t);
		}
	}

	private void enterPaintMode(Minecraft client, boolean forceAddMode, boolean paintCurrentImmediately) {
		if (client == null || client.player == null || client.level == null) {
			return;
		}
		enterPaintMode(forceAddMode, paintCurrentImmediately);
	}

	void enterPaintMode(boolean forceAddMode, boolean paintCurrentImmediately) {
		if (!hoverValid && !tapPerformed) {
			return;
		}

		// Zero is a real position: the block at the world origin.
		long seedPosLong = tapPerformed ? tapPosLong : hoverPosLong;
		long currentPosLong = hoverValid ? hoverPosLong : seedPosLong;

		held = true;
		startPaintSessionAt(seedPosLong, forceAddMode);

		// Seed the paint session by ensuring the starting position is included.
		hasLastPaintPos = true;
		lastPaintPosLong = seedPosLong;
		paintAt(seedPosLong);

		if (paintCurrentImmediately && currentPosLong != seedPosLong) {
			lastPaintPosLong = currentPosLong;
			paintAt(currentPosLong);
		}
	}

	private void tickPaintSession(Minecraft client) {
		if (!hoverValid) {
			return;
		}
		long posLong = hoverPosLong;
		if (hasLastPaintPos && posLong == lastPaintPosLong) {
			return;
		}
		hasLastPaintPos = true;
		lastPaintPosLong = posLong;
		paintAt(client, posLong);
	}

	private void startPaintSessionAt(long seedPosLong, boolean forceAddMode) {
		WaypointManager waypointManager = context.waypointManager();
		paintSubtractMode = false;
		paintSubtractSinglesOnly = false;
		paintClumpId = null;
		paintOwnClump = false;
		paintDirty = false;
		WaypointMenuNavigation.State nav = WaypointMenuContextService.peekNavigation(context.foldedContextKeyForCurrent());
		paintContainer = resolveQuickCreateContainer(nav);
		paintAllowClumpInteraction = nav == null || nav.stack().isEmpty() || nav.activeType() != WaypointMenuNavigation.ScopeType.ITEM;

		tmpQuickPos.set(BlockPos.getX(seedPosLong), BlockPos.getY(seedPosLong), BlockPos.getZ(seedPosLong));
		if (forceAddMode) {
			return;
		}

		Waypoint clumpAt = waypointManager.getClumpAt(tmpQuickPos);
		if (clumpAt != null && clumpAt.getType() == Waypoint.Type.CLUMP) {
			if (!context.allowsWaypointInWaypointMenuNavigationScope(clumpAt.getId())) {
				clumpAt = null;
			}
		}
		if (clumpAt != null && clumpAt.getType() == Waypoint.Type.CLUMP) {
			if (!isProtected(clumpAt) && waypointManager.isClumpOpen(clumpAt.getId())) {
				paintSubtractMode = true;
				paintClumpId = clumpAt.getId();
				return;
			}
		}

		Waypoint normalAt = waypointManager.getNormalAt(tmpQuickPos);
		if (normalAt != null && normalAt.getType() == Waypoint.Type.NORMAL && !isProtected(normalAt)) {
			if (!context.allowsWaypointInWaypointMenuNavigationScope(normalAt.getId())) {
				return;
			}
			paintSubtractMode = true;
			paintSubtractSinglesOnly = true;
		}
	}

	private void markPaintChanged() {
		paintDirty = true;
		paintChangeCount++;
	}

	private void paintAt(Minecraft client, long posLong) {
		if (client == null || client.player == null || client.level == null) return;
		paintAt(posLong);
	}

	void paintAt(long posLong) {
		long previousChange = paintChangeCount;
		try {
			applyPaintAt(posLong);
		} finally {
			// Notify after the complete mutation, including removal of an emptied clump.
			// Sharing batches these notifications; disk persistence still waits for release.
			if (paintChangeCount != previousChange) context.notifyWaypointsChanged();
		}
	}

	private void applyPaintAt(long posLong) {
		WaypointManager waypointManager = context.waypointManager();

		tmpQuickPos.set(BlockPos.getX(posLong), BlockPos.getY(posLong), BlockPos.getZ(posLong));
		String seedNameForNewMember = "";

		if (paintSubtractMode) {
			if (paintSubtractSinglesOnly) {
				Waypoint normalAt = waypointManager.getNormalAt(tmpQuickPos);
				if (normalAt == null || isProtected(normalAt)) {
					return;
				}
				if (!context.allowsWaypointInWaypointMenuNavigationScope(normalAt.getId())) {
					return;
				}
				waypointManager.removeWaypoint(normalAt);
				markPaintChanged();
				return;
			}
			if (paintClumpId == null) {
				return;
			}
			Waypoint clump = waypointManager.getById(paintClumpId);
			ClumpData data = clump != null ? waypointManager.getClumpData(paintClumpId) : null;
			if (clump == null || data == null || clump.getType() != Waypoint.Type.CLUMP) {
				return;
			}
			if (!waypointManager.isClumpOpen(paintClumpId) || isProtected(clump)) {
				return;
			}
			if (!data.contains(tmpQuickPos)) {
				return;
			}
			ClumpData.Member removed = waypointManager.removeMemberFromClump(paintClumpId, tmpQuickPos);
			if (removed != null) {
				markPaintChanged();
				if (data.size() <= 0) {
					// If the clump is fully erased, remove it immediately so no "origin" block can re-render mid-hold.
					waypointManager.removeWaypoint(clump);
					paintClumpId = null;
					paintOwnClump = false;
				}
			}
			return;
		}

		if (paintClumpId == null) {
			Waypoint adjacent = getSingleAdjacentOpenClumpFast(tmpQuickPos);
			if (adjacent != null && (!paintAllowClumpInteraction || !context.allowsWaypointInWaypointMenuNavigationScope(adjacent.getId()))) {
				adjacent = null;
			}
			if (adjacent != null && adjacent.getType() == Waypoint.Type.CLUMP && !isProtected(adjacent)) {
				paintClumpId = adjacent.getId();
			} else {
				Integer seedColor = null;
				float seedHueDeg = 0.0f;
				float seedSaturation = 0.0f;
				float seedValue = 1.0f;
				if (waypointManager.isOccupied(tmpQuickPos)) {
					Waypoint normalAt = waypointManager.getNormalAt(tmpQuickPos);
					if (normalAt == null || isProtected(normalAt)) {
						return;
					}
					if (!context.allowsWaypointInWaypointMenuNavigationScope(normalAt.getId())) {
						return;
					}
					seedNameForNewMember = normalAt.getName() != null ? normalAt.getName() : "";
					seedColor = normalAt.getColor();
					seedHueDeg = normalAt.getHueDeg();
					seedSaturation = normalAt.getSaturation();
					seedValue = normalAt.getValue();
					waypointManager.removeWaypoint(normalAt);
				}
				BlockPos stablePos = tmpQuickPos.immutable();
				int clumpColor = seedColor != null ? seedColor : context.pickNewWaypointColor(Waypoint.Type.CLUMP);
				Waypoint createdClump = waypointManager.createWaypoint(stablePos, "", clumpColor, context.defaultIconId(), false, Waypoint.Type.CLUMP);
				pressCreatedId = createdClump.getId();
				context.initializeNewWaypoint(stablePos, createdClump);
				// A paint session remains editable while it seeds members and after release.
				waypointManager.setClumpOpen(createdClump.getId(), true);
				if (seedColor != null) {
					createdClump.setColor(seedColor);
					createdClump.setColorHsv(seedHueDeg, seedSaturation, seedValue);
				}
				applyQuickCreateContainerToWaypoint(createdClump, paintContainer);
				context.placeNewUserWaypointInParty(createdClump);
				paintContainer = actualContainerForWaypoint(createdClump);
				WaypointMenuNavigation.State nav = WaypointMenuContextService.peekNavigation(context.foldedContextKeyForCurrent());
				boolean exitedDeaths = resetWaypointMenuNavigationIfDeathsFolderActive(nav);
				boolean navChanged = navigateToContainerAfterQuickCreateIfNeeded(nav, paintContainer);
				if (exitedDeaths || navChanged) {
					context.notifyWaypointMenuNavigationChangedIfOpen();
				}
				paintClumpId = createdClump.getId();
				paintOwnClump = true;
				markPaintChanged();
			}
		}

		Waypoint clump = waypointManager.getById(paintClumpId);
		ClumpData data = clump != null ? waypointManager.getClumpData(paintClumpId) : null;
		if (clump == null || data == null || clump.getType() != Waypoint.Type.CLUMP) {
			return;
		}
		if (!waypointManager.isClumpOpen(paintClumpId) || isProtected(clump)) {
			return;
		}
		if (data.contains(tmpQuickPos)) {
			return;
		}

		Waypoint existing = waypointManager.getWaypointAt(tmpQuickPos);
		if (existing != null) {
			if (!context.allowsWaypointInWaypointMenuNavigationScope(existing.getId())) {
				return;
			}
			if (existing.getType() == Waypoint.Type.NORMAL) {
				if (isProtected(existing)) {
					return;
				}
				String name = existing.getName() != null ? existing.getName() : "";
				BlockPos stablePos = tmpQuickPos.immutable();
				waypointManager.removeWaypoint(existing);
				if (waypointManager.addMemberToClump(clump, stablePos, name)) {
					markPaintChanged();
				}
				return;
			}
			return;
		}
		if (waypointManager.addMemberToClump(clump, tmpQuickPos.immutable(), seedNameForNewMember)) {
			markPaintChanged();
		}
	}

	private void finishPaintSession() {
		WaypointManager waypointManager = context.waypointManager();
		if (paintClumpId == null) {
			if (paintDirty) {
				context.saveWaypoints();
			}
			return;
		}
		Waypoint clump = waypointManager.getById(paintClumpId);
		ClumpData data = clump != null ? waypointManager.getClumpData(paintClumpId) : null;
		if (clump == null || data == null || clump.getType() != Waypoint.Type.CLUMP) {
			if (paintDirty) {
				context.saveWaypoints();
			}
			return;
		}
		if (data.size() <= 0) {
			waypointManager.removeWaypoint(clump);
			markPaintChanged();
		} else if (paintOwnClump) {
			waypointManager.setClumpOpen(paintClumpId, true);
		}
		if (paintDirty) {
			context.saveWaypoints();
		}
	}
}
