package com.wwaypoints.client.screen;

import org.lwjgl.glfw.GLFW;

import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class PresetLibraryScreen extends PresetLibraryScreenState {
	final PresetLibraryRenderer renderer = new PresetLibraryRenderer(this);
	final PresetLibraryInvitations invitations = new PresetLibraryInvitations(this);
	public PresetLibraryScreen(Screen parent) {
		this(parent, false);
	}

	public PresetLibraryScreen(Screen parent, boolean embeddedMode) {
		super(parent, embeddedMode);
	}

	net.minecraft.client.gui.Font uiFont() {
		return this.font != null ? this.font : Minecraft.getInstance().font;
	}

	Minecraft minecraftClient() {
		return this.minecraft;
	}

	public void initEmbedded(int x, int y, int w, int h) {
		initEmbedded(x, y, w, h, x, y, w, h);
	}

	public void initEmbedded(int x, int y, int w, int h, int modalX, int modalY, int modalW, int modalH) {
		//? if <1.21.4 {

		/*Minecraft client = Minecraft.getInstance();
		if (this.minecraft == null) {
			this.minecraft = client;
		}
		if (this.font == null) {
			this.font = client.font;
		}
		*///?}
		this.embeddedX = x;
		this.embeddedY = y;
		this.embeddedW = Math.max(320, w);
		this.embeddedH = Math.max(260, h);
		this.modalViewportX = modalX;
		this.modalViewportY = modalY;
		this.modalViewportW = Math.max(320, modalW);
		this.modalViewportH = Math.max(260, modalH);
		this.init();
	}

	//? if >=1.20.2 && <26 {
	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		// The library supplies its own panel surface, including in embedded mode.
	}
	//?}

	@Override
	protected void init() {
		blockPropertiesModal.edits.finish();
		this.clearWidgets();
		myPresetRowWidgets.clear();
		myPresetTooltips.clear();
		renameBox = null;
		duplicateNameBox = null;
		LabelPresetStore.ensureLoaded();

		initLayout();
		invitations.refresh();
		rebuildRows();
		myPresetsScroll = UiListViewport.clampPixelScroll(myPresetsScroll, myPresetMaxScroll());
		if (activeView == View.MY_PRESETS) {
			initMyPresetRows();
			invitations.init();
		}
		initFooterButtons();
		initModalWidgets();
	}

	@Override
	public void tick() {
		super.tick();
		invitations.tick();
	}

	@Override
	int myPresetRowsTop() { return super.myPresetRowsTop() + invitations.height(); }

	private void initMyPresetRows() {
		PresetLibraryMyPresetRows.init(this);
	}

	void initInlineRenameBox(LabelPreset preset, MyPresetRowLayout layout, int rowY, int renameW) {
		if (preset == null || preset.id == null || !preset.id.equals(editingPresetId)) {
			return;
		}
		String renameValue = preset.name != null ? preset.name : "";
		int inlineRenameW = Math.min(renameW, Math.max(Math.min(118, renameW), uiFont().width(renameValue) + 34));
		renameBox = new EditBox(uiFont(), layout.nameX() - 4, rowY + layout.renameYOffset(MY_PRESET_ROW_H, NAME_FIELD_H), inlineRenameW, NAME_FIELD_H, Component.literal("Preset name"));
		renameBox.setMaxLength(64);
		renameBox.setBordered(true);
		renameBox.setValue(renameValue);
		renameBox.setCursorPosition(renameBox.getValue().length());
		renameBox.setHighlightPos(renameBox.getCursorPosition());
		registerMyPresetRowWidget(preset, renameBox);
		addLibraryWidget(renameBox);
		this.setFocused(renameBox);
		renameBox.setFocused(true);
	}

	private void initModalWidgets() {
		if (createModalOpen) {
			addRenderableWidget(new RenderCallbackWidget(panelX, panelY, panelW, panelH,
				(graphics, mouseX, mouseY, delta) -> renderer.renderCreateFromView(graphics, renderMouseX, renderMouseY)));
			initCreateFromNameField();
		}
		if (duplicateModalPreset != null) {
			addRenderableWidget(new RenderCallbackWidget(panelX, panelY, panelW, panelH,
				(graphics, mouseX, mouseY, delta) -> renderer.renderDuplicatePresetModal(graphics, renderMouseX, renderMouseY)));
			initDuplicateNameField();
		}
		if (importModalOpen) {
			addRenderableWidget(new RenderCallbackWidget(panelX, panelY, panelW, panelH,
				(graphics, mouseX, mouseY, delta) -> renderer.renderImportModal(graphics, renderMouseX, renderMouseY)));
		}
		PresetLibraryBlockPropertiesModal.init(this);
	}

	public interface PresetLibraryParent {
		void onPresetLibraryClosed();

		default void openPresetForEditing(String presetId) {
			onPresetLibraryClosed();
		}
	}

	public boolean hasOpenModal() {
		return createModalOpen || duplicateModalPreset != null || importModalOpen || deleteModalPreset != null || blockPropertiesModal.active();
	}

	void rebuildRows() {
		myRows = LabelPresetStore.myPresets();
		builtInRows = new ArrayList<>(BuiltInPresets.all());
	}

	void registerMyPresetRowWidget(LabelPreset preset, AbstractWidget widget) {
		if (preset == null || preset.id == null || widget == null) return;
		myPresetRowWidgets.computeIfAbsent(preset.id, id -> new ArrayList<>()).add(widget);
	}

	void addLibraryWidget(AbstractWidget widget) {
		if (widget != null) {
			boolean rowWidget = myPresetRowWidgets.values().stream().anyMatch(widgets -> widgets.contains(widget));
			if (rowWidget) {
				addWidget(widget);
				addRenderableOnly(new RenderCallbackWidget(0, 0, 0, 0, (graphics, mouseX, mouseY, delta) ->
					PresetLibraryMyPresetRows.renderWidget(this, widget, graphics, mouseX, mouseY, delta)));
			} else {
				addRenderableWidget(widget);
			}
		}
	}

	private void initCreateFromNameField() {
		int fieldW = createNameFieldW();
		int fieldX = createNameFieldX(fieldW);
		int fieldY = createNameFieldY();
		if ((presetNameDraft == null || presetNameDraft.isBlank()) && selectedBuiltIn != null) {
			presetNameDraft = LabelPresetStore.suggestedNameForBuiltIn(selectedBuiltIn.builtInId());
			presetNameUserModified = false;
		}
		createNameBox = new PresetLibraryModalEditBox(
			this.font,
			fieldX,
			fieldY,
			fieldW,
			NAME_FIELD_H,
			Component.literal("Preset name"),
			() -> createModalOpen,
			() -> createModalOpenedAtMs,
			this::createModalX,
			this::createModalY,
			this::createModalW,
			this::createModalH
		);
		createNameBox.setMaxLength(32);
		createNameBox.setBordered(true);
		createNameBox.setValue(presetNameDraft != null ? presetNameDraft : "");
		createNameBox.setCursorPosition(createNameBox.getValue().length());
		createNameBox.setHighlightPos(createNameBox.getCursorPosition());
		createNameBox.setResponder(v -> {
			presetNameDraft = v != null ? v : "";
			if (!suppressPresetNameResponder) {
				presetNameUserModified = true;
			}
			validationError = "";
		});
		addRenderableWidget(createNameBox);
	}

	private void initDuplicateNameField() {
		int fieldW = duplicateNameFieldW();
		int fieldX = duplicateNameFieldX(fieldW);
		int fieldY = duplicateNameFieldY();
		duplicateNameBox = new PresetLibraryModalEditBox(
			this.font,
			fieldX,
			fieldY,
			fieldW,
			NAME_FIELD_H,
			Component.literal("Preset name"),
			() -> duplicateModalPreset != null,
			() -> duplicateModalOpenedAtMs,
			this::duplicateModalX,
			this::duplicateModalY,
			this::duplicateModalW,
			this::duplicateModalH
		);
		duplicateNameBox.setMaxLength(32);
		duplicateNameBox.setBordered(true);
		duplicateNameBox.setValue(duplicateNameDraft != null ? duplicateNameDraft : "");
		duplicateNameBox.setCursorPosition(duplicateNameBox.getValue().length());
		duplicateNameBox.setHighlightPos(duplicateNameBox.getCursorPosition());
		duplicateNameBox.setResponder(v -> {
			duplicateNameDraft = v != null ? v : "";
			duplicateValidationError = "";
		});
		addRenderableWidget(duplicateNameBox);
		this.setFocused(duplicateNameBox);
		duplicateNameBox.setFocused(true);
	}

	private void initFooterButtons() {
		if (activeView == View.MY_PRESETS) {
			int y = panelY + panelH - PAD - MY_PRESET_FOOTER_BUTTON_H;
			int doneX = panelX + PAD;
			int doneW = 76;
			int createW = 104;
			int createX = panelX + panelW - PAD - createW;
			addRenderableWidget(new UiButton(createX, y, createW, MY_PRESET_FOOTER_BUTTON_H, Component.literal("Create New"), this::openCreateFrom, true, UiButton.Style.PRIMARY));
			addRenderableWidget(new UiButton(doneX, y, doneW, MY_PRESET_FOOTER_BUTTON_H, Component.literal("Done"), this::closeToParent, true));
		}
	}

	private void openCreateFrom() {
		commitInlineRename();
		selectedBuiltIn = builtInRows.isEmpty() ? null : builtInRows.get(0);
		presetNameDraft = selectedBuiltIn != null ? LabelPresetStore.suggestedNameForBuiltIn(selectedBuiltIn.builtInId()) : "";
		presetNameUserModified = false;
		validationError = "";
		createModalOpen = true;
		createModalOpenedAtMs = System.currentTimeMillis();
		this.init();
	}

	void cancelCreateFlow() {
		selectedBuiltIn = null;
		presetNameDraft = "";
		presetNameUserModified = false;
		validationError = "";
		createModalOpen = false;
		createModalOpenedAtMs = 0L;
		this.init();
	}

	void openDuplicateModal(LabelPreset preset) {
		if (preset == null || preset.id == null) return;
		commitInlineRename();
		duplicateModalPreset = preset;
		duplicateNameDraft = LabelPresetStore.suggestedCopyName(preset);
		duplicateValidationError = "";
		duplicateModalOpenedAtMs = System.currentTimeMillis();
		this.init();
	}

	void closeDuplicateModal() {
		duplicateModalPreset = null;
		duplicateNameDraft = "";
		duplicateValidationError = "";
		duplicateModalOpenedAtMs = 0L;
		this.init();
	}

	void openImportModal() {
        PresetLibraryImportExport.openRequests(this);
    }

	void closeImportModal() {
		importModalOpen = false;
		importModalOpenedAtMs = 0L;
		this.init();
	}

	void setCreateNameDraft(String value) {
		presetNameDraft = value != null ? value : "";
		if (createNameBox != null) {
			suppressPresetNameResponder = true;
			createNameBox.setValue(presetNameDraft);
			createNameBox.setCursorPosition(createNameBox.getValue().length());
			createNameBox.setHighlightPos(createNameBox.getCursorPosition());
			suppressPresetNameResponder = false;
		}
	}

	void confirmDuplicatePreset() {
		if (duplicateModalPreset == null || duplicateModalPreset.id == null) return;
		String name = duplicateNameBox != null ? duplicateNameBox.getValue() : duplicateNameDraft;
		name = LabelPresetStore.normalizePresetName(name);
		if (!LabelPresetStore.isValidPresetName(name)) {
			duplicateValidationError = "Name is required.";
			if (duplicateNameBox != null) {
				duplicateNameBox.setFocused(true);
				setFocused(duplicateNameBox);
			}
			return;
		}
		LabelPreset source = duplicateModalPreset;
		LabelPreset created = LabelPresetStore.duplicatePreset(source.id, name);
		if (created == null || created.id == null) {
			duplicateValidationError = "Preset could not be copied.";
			return;
		}
		duplicateModalPreset = null;
		duplicateNameDraft = "";
		duplicateValidationError = "";
		duplicateModalOpenedAtMs = 0L;
		statusMessage = "Copied " + LabelPresetStore.displayName(created);
		statusColor = UiTheme.text();
		statusMessageUntilMs = System.currentTimeMillis() + 2200L;
		if (parent instanceof PresetLibraryParent refreshable) {
			refreshable.onPresetLibraryClosed();
		}
		rebuildRows();
		this.init();
	}

	@Override
	public void removed() {
		blockPropertiesModal.edits.finish();
		super.removed();
	}

	private void closeToParent() {
		commitInlineRename();
		if (parent instanceof PresetLibraryParent refreshable) {
			refreshable.onPresetLibraryClosed();
		}
		if (embeddedMode) {
			return;
		}
		if (this.minecraft != null) ScreenPopupHost.closeTo(parent);
	}

	void confirmCreatePreset() {
		String name = createNameBox != null ? createNameBox.getValue() : presetNameDraft;
		name = LabelPresetStore.normalizePresetName(name);
		if (!LabelPresetStore.isValidPresetName(name)) {
			validationError = "Name is required.";
			if (createNameBox != null) {
				createNameBox.setFocused(true);
				setFocused(createNameBox);
			}
			return;
		}
		if (selectedBuiltIn == null) {
			validationError = "Choose a starting preset.";
			return;
		}
		LabelPreset created = LabelPresetStore.createFromBuiltIn(selectedBuiltIn.builtInId(), name);
		if (created == null || created.id == null) {
			validationError = "Preset could not be created.";
			return;
		}
		createModalOpen = false;
		presetNameDraft = "";
		presetNameUserModified = false;
		selectedBuiltIn = null;
		statusMessage = "Created " + LabelPresetStore.displayName(created);
		statusColor = UiTheme.text();
		statusMessageUntilMs = System.currentTimeMillis() + 2200L;
		if (parent instanceof PresetLibraryParent refreshable) {
			refreshable.onPresetLibraryClosed();
		}
		rebuildRows();
		this.init();
	}

	void openDeleteConfirmation(LabelPreset preset) {
		if (preset == null) return;
		List<LabelPreset> replacements = PresetDeletionService.replacementPresetsFor(preset);
		PresetDeleteConfirmScreen.AffectCounts counts = PresetDeletionService.countAffectedWaypoints(preset);
		boolean hasSavedReferences = counts != null && counts.total() > 0;
		boolean modified = !PresetDeletionService.presetMatchesOrigin(preset);
		if (!hasSavedReferences && !modified) {
			commitInlineRename();
			PresetDeletionService.applyDeletion(preset, null);
			rebuildRows();
			this.init();
			return;
		}
		if (hasSavedReferences && replacements.isEmpty()) {
			WaypointsClient.toast("At least one other label preset is required.");
			return;
		}
		deleteModalPreset = preset;
		deleteModalCounts = counts != null ? counts : new PresetDeleteConfirmScreen.AffectCounts(0, 0);
		deleteModalReplacements = replacements;
		deleteModalReplacement = replacements.isEmpty() ? null : replacements.get(0);
		deleteModalShowImpact = hasSavedReferences;
		deleteModalDropdownOpen = false;
		deleteModalOpenedAtMs = System.currentTimeMillis();
		deleteModalDropdownOpenedAtMs = 0L;
		deleteModalDropdownClosedAtMs = 0L;
		deleteModalDropdownScroll = 0.0;
		commitInlineRename();
	}

	void closeDeleteModal() {
		deleteModalPreset = null;
		deleteModalCounts = new PresetDeleteConfirmScreen.AffectCounts(0, 0);
		deleteModalReplacements = List.of();
		deleteModalReplacement = null;
		deleteModalShowImpact = false;
		deleteModalDropdownOpen = false;
		deleteModalOpenedAtMs = 0L;
		deleteModalDropdownOpenedAtMs = 0L;
		deleteModalDropdownClosedAtMs = 0L;
		deleteModalDropdownScroll = 0.0;
	}

	void confirmDeleteModal() {
		if (deleteModalPreset == null) return;
		LabelPreset preset = deleteModalPreset;
		LabelPreset replacement = deleteModalShowImpact ? deleteModalReplacement : null;
		if (deleteModalShowImpact && replacement == null) return;
		closeDeleteModal();
		PresetDeletionService.applyDeletion(preset, replacement);
		rebuildRows();
		this.init();
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		int mx = (int)Math.round(mouseX / screenScale);
		int my = (int)Math.round(mouseY / screenScale);
		renderMouseX = mx;
		renderMouseY = my;
		boolean modalActive = deleteModalPreset != null || createModalOpen || duplicateModalPreset != null || importModalOpen || blockPropertiesModal.active();
		int bgMx = modalActive ? -100000 : mx;
		int bgMy = modalActive ? -100000 : my;
		if (embeddedMode) {
			g.fill(panelX, panelY, panelX + panelW, panelY + panelH, UiTheme.popupPanelBg() | 0xFF000000);
			advanceMyPresetAnimations();
			renderer.renderMyPresetsView(g, bgMx, bgMy);
			updateMyPresetRowWidgetPositions();
			renderer.renderStatus(g);
			super.render(g, bgMx, bgMy, delta);
			renderer.renderDeletePresetModal(g, mx, my);
			return;
		}
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(screenScale, screenScale);
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			g.fill(0, 0, this.width, this.height, UiTheme.overlayDim());
		}
		boolean openPosePushed = false;
		if (UiAnimations.all() && !ScreenPopupHost.isRenderingHostedPopup()) {
			UiAnimations.OpenProfile openProfile = UiAnimations.allOpenProfile();
			float openT = UiAnimations.progress(screenOpenAnimStartMs, openProfile.durationMs());
			if (openT < 1.0F) {
				float e = UiAnimations.ease(openT, openProfile.curve());
				float scale = openProfile.startScale() + (1.0F - openProfile.startScale()) * e + openProfile.overshoot() * (float)Math.sin(e * Math.PI);
				float settleY = (1.0F - e) * openProfile.slideUpPx();
				float cx = panelX + panelW / 2.0F;
				float cy = panelY + panelH / 2.0F;
				com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
				com.wwaypoints.client.compat.GuiCompat.pose(g).translate(cx, cy + settleY);
				com.wwaypoints.client.compat.GuiCompat.pose(g).scale(scale, scale);
				com.wwaypoints.client.compat.GuiCompat.pose(g).translate(-cx, -cy);
				openPosePushed = true;
			}
		}
		g.fill(panelX - 8, panelY - 8, panelX + panelW + 8, panelY + panelH + 8,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupPanelShadow() : 0xE80B0D10);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, panelX - 8, panelY - 8, panelW + 16, panelH + 16, 0x80606A75);
		g.fill(panelX, panelY, panelX + panelW, panelY + panelH,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupPanelBg() : 0x70101010);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, panelX, panelY, panelW, panelH, UiTheme.panelBorder());
		g.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupHeaderBg() : UiTheme.panelHeaderBg());
		g.drawCenteredString(uiFont(), Component.literal(renderer.titleText()), panelX + panelW / 2, panelY + 5, UiTheme.text());
		if (activeView == View.MY_PRESETS) {
			advanceMyPresetAnimations();
			renderer.renderMyPresetsView(g, bgMx, bgMy);
			updateMyPresetRowWidgetPositions();
		}
		renderer.renderStatus(g);

		super.render(g, bgMx, bgMy, delta);
		renderer.renderDeletePresetModal(g, mx, my);
		if (openPosePushed) {
			com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
		}
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
		renderMyPresetTooltips(g, mx, my, mouseX, mouseY);
	}

	void renderMyPresetTooltips(GuiGraphics g, int hoverMouseX, int hoverMouseY, int tooltipMouseX, int tooltipMouseY) {
		if (blockPropertiesModal.active()) {
			if (blockPropertiesModal.blockDisplayToggle != null) blockPropertiesModal.blockDisplayToggle.renderLockTooltip(
				g, uiFont(), hoverMouseX, hoverMouseY, tooltipMouseX, tooltipMouseY);
			return;
		}
		myPresetTooltips.renderRegistered(g, uiFont(), hoverMouseX, hoverMouseY, tooltipMouseX, tooltipMouseY);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (PresetLibraryKeybindController.handleMouseClicked(this, scaled)) {
			return true;
		}
		if (deleteModalPreset != null) {
			return PresetLibraryModalClickHandler.handleDeleteModalClick(this, scaled.x(), scaled.y(), scaled.button());
		}
		if (blockPropertiesModal.active()) {
			return PresetLibraryBlockPropertiesModal.mouseClicked(this, scaled, doubleClick);
		}
		if (createModalOpen) {
			if (createNameBox != null && createNameBox.isMouseOver(scaled.x(), scaled.y())) {
				return super.mouseClicked(scaled, doubleClick);
			}
			return PresetLibraryModalClickHandler.handleCreateModalClick(this, scaled.x(), scaled.y(), scaled.button());
		}
		if (duplicateModalPreset != null) {
			if (duplicateNameBox != null && duplicateNameBox.isMouseOver(scaled.x(), scaled.y())) {
				return super.mouseClicked(scaled, doubleClick);
			}
			return PresetLibraryModalClickHandler.handleDuplicateModalClick(this, scaled.x(), scaled.y(), scaled.button());
		}
		if (importModalOpen) {
			return PresetLibraryModalClickHandler.handleImportModalClick(this, scaled.x(), scaled.y(), scaled.button());
		}
		if (scaled.button() == 0 && renameBox != null && editingPresetId != null) {
			if (renameBox.isMouseOver(scaled.x(), scaled.y())) {
				return super.mouseClicked(scaled, doubleClick);
			}
			commitInlineRename();
		}
		if (scaled.button() == 0 && activeView == View.MY_PRESETS && myPresetMaxScroll() > 0.5
			&& scaled.x() >= myPresetScrollbarTrackX() - 5 && scaled.x() <= myPresetScrollbarTrackX() + 9
			&& scaled.y() >= myPresetRowsTop() && scaled.y() <= myPresetRowsBottom()) {
			int thumbY = myPresetScrollbarThumbY();
			int thumbH = myPresetScrollbarThumbH();
			if (scaled.y() >= thumbY && scaled.y() <= thumbY + thumbH) {
				myPresetScrollbarGrabOffset = scaled.y() - thumbY;
			} else {
				myPresetScrollbarGrabOffset = thumbH / 2.0;
				scrollMyPresetsToThumb(scaled.y() - myPresetScrollbarGrabOffset);
				this.init();
			}
			draggingMyPresetScrollbar = true;
			draggingPresetId = null;
			dragMoved = false;
			return true;
		}
		if (scaled.button() == 0 && activeView == View.MY_PRESETS) {
			int idx = myPresetNameIndexAt(scaled.x(), scaled.y());
			if (idx >= 0 && idx < myRows.size()) {
				LabelPreset p = myRows.get(idx);
				long now = System.currentTimeMillis();
				boolean timedDoubleClick = p != null && p.id != null && p.id.equals(lastMyPresetNameClickId) && now - lastMyPresetNameClickMs <= 450L;
				lastMyPresetNameClickId = p != null ? p.id : null;
				lastMyPresetNameClickMs = now;
				if (doubleClick || timedDoubleClick) {
					beginInlineRename(p);
					return true;
				}
				draggingPresetId = p != null ? p.id : null;
				dragStartIndex = idx;
				dragTargetIndex = idx;
				dragStartY = scaled.y();
				dragCurrentY = scaled.y();
				dragMoved = false;
				return true;
			}
			idx = myPresetDragHandleIndexAt(scaled.x(), scaled.y());
			if (idx >= 0 && idx < myRows.size()) {
				LabelPreset p = myRows.get(idx);
				draggingPresetId = p != null ? p.id : null;
				dragStartIndex = idx;
				dragTargetIndex = idx;
				dragStartY = scaled.y();
				dragCurrentY = scaled.y();
				dragMoved = false;
				return true;
			}
		}
		return super.mouseClicked(scaled, doubleClick);
	}

	@Override
	public boolean mouseScrolled(
		double mouseX,
		double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		//? if <1.20.2
		//double deltaX = 0.0;
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (deleteModalPreset != null) {
			if (deleteModalDropdownOpen) {
				int modalW = deleteModalW();
				int x = deleteModalX();
				int y = deleteModalY();
				int dropdownX = x + 18;
				int dropdownY = y + 170;
				int dropdownW = modalW - 36;
				int dropdownH = 46;
				int rowH = 46;
				int menuY = dropdownY + dropdownH + 3;
				int menuH = Math.min(4, deleteModalReplacements.size()) * rowH;
				if (mx >= dropdownX && mx <= dropdownX + dropdownW && my >= menuY && my <= menuY + menuH) {
					int maxScroll = Math.max(0, deleteModalReplacements.size() * rowH - menuH);
					deleteModalDropdownScroll = UiListViewport.scrollPixelsByWheel(deleteModalDropdownScroll, deltaY, 24.0, maxScroll);
				}
			}
			return true;
		}
		if (createModalOpen) {
			return true;
		}
		if (duplicateModalPreset != null) {
			return true;
		}
		if (importModalOpen) {
			return true;
		}
		if (blockPropertiesModal.active()) return true;
		if (activeView == View.MY_PRESETS && mx >= panelX && mx <= panelX + panelW && my >= myPresetRowsTop() && my <= myPresetRowsBottom()) {
			double maxScroll = myPresetMaxScroll();
			if (maxScroll > 0.5) {
				myPresetsScroll = UiListViewport.scrollPixelsByWheel(myPresetsScroll, deltaY, 28.0, maxScroll);
				draggingPresetId = null;
				dragMoved = false;
				this.init();
				return true;
			}
		}
		//? if >=1.20.2 {
		return super.mouseScrolled(mx, my, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mx, my, deltaY);
		*///?}
	}

	private void beginInlineRename(LabelPreset preset) {
		if (preset == null || preset.id == null) return;
		draggingPresetId = null;
		editingPresetId = preset.id;
		this.init();
	}

	void commitInlineRename() {
		if (editingPresetId == null || renameBox == null) {
			editingPresetId = null;
			renameBox = null;
			return;
		}
		String value = renameBox.getValue() != null ? renameBox.getValue().trim() : "";
		String id = editingPresetId;
		editingPresetId = null;
		renameBox = null;
		if (!value.isEmpty()) {
			LabelPresetStore.renamePreset(id, value);
		}
		this.init();
	}

	private void cancelInlineRename() {
		editingPresetId = null;
		renameBox = null;
		this.init();
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (deleteModalPreset != null) {
			return true;
		}
		if (createModalOpen) {
			if (createNameBox != null && this.getFocused() == createNameBox) {
				return super.mouseReleased(scaled);
			}
			return true;
		}
		if (duplicateModalPreset != null) {
			if (duplicateNameBox != null && this.getFocused() == duplicateNameBox) {
				return super.mouseReleased(scaled);
			}
			return true;
		}
		if (importModalOpen) {
			return true;
		}
		if (blockPropertiesModal.active()) {
			boolean handled = super.mouseReleased(scaled);
			if (scaled.button() == 0) blockPropertiesModal.edits.finish();
			return handled;
		}
		if (scaled.button() == 0 && draggingMyPresetScrollbar) {
			draggingMyPresetScrollbar = false;
			return true;
		}
		if (scaled.button() == 0 && draggingPresetId != null) {
			if (dragMoved && dragTargetIndex >= 0) {
				LabelPresetStore.movePreset(draggingPresetId, dragTargetIndex);
			}
			draggingPresetId = null;
			dragStartIndex = -1;
			dragTargetIndex = -1;
			dragMoved = false;
			this.init();
			return true;
		}
		return super.mouseReleased(scaled);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (deleteModalPreset != null) {
			return true;
		}
		if (createModalOpen) {
			if (createNameBox != null && this.getFocused() == createNameBox) {
				return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
			}
			return true;
		}
		if (duplicateModalPreset != null) {
			if (duplicateNameBox != null && this.getFocused() == duplicateNameBox) {
				return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
			}
			return true;
		}
		if (importModalOpen) {
			return true;
		}
		if (blockPropertiesModal.active()) {
			// The focused slider owns the gesture even when the pointer leaves the modal.
			return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
		}
		if (renameBox != null && editingPresetId != null && this.getFocused() == renameBox) {
			return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
		}
		if (scaled.button() == 0 && draggingMyPresetScrollbar) {
			scrollMyPresetsToThumb(scaled.y() - myPresetScrollbarGrabOffset);
			this.init();
			return true;
		}
		if (scaled.button() == 0 && activeView == View.MY_PRESETS && draggingPresetId != null) {
			dragCurrentY = scaled.y();
			if (Math.abs(dragCurrentY - dragStartY) > 3.0) {
				dragMoved = true;
			}
			boolean scrolled = autoScrollMyPresetsDuringDrag(dragCurrentY);
			int idx = (int)Math.floor((dragCurrentY - myPresetRowTop(0) + MY_PRESET_ROW_H / 2.0) / MY_PRESET_ROW_H);
			dragTargetIndex = Math.max(0, Math.min(maxReorderableMyPresetIndex(), idx));
			if (scrolled) {
				this.init();
			}
			return true;
		}
		return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (PresetLibraryKeybindController.handleKeyPressed(this, event)) {
			return true;
		}
		if (event != null && deleteModalPreset != null) {
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				if (deleteModalDropdownOpen) {
					closeDeleteModalDropdown();
				} else {
					closeDeleteModal();
				}
				return true;
			}
			return true;
		}
		if (event != null && createModalOpen) {
			if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
				confirmCreatePreset();
				return true;
			}
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				cancelCreateFlow();
				return true;
			}
		}
		if (event != null && duplicateModalPreset != null) {
			if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
				confirmDuplicatePreset();
				return true;
			}
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				closeDuplicateModal();
				return true;
			}
		}
		if (event != null && importModalOpen) {
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				closeImportModal();
				return true;
			}
			return true;
		}
		if (event != null && blockPropertiesModal.active()) {
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				PresetLibraryBlockPropertiesModal.close(this);
				return true;
			}
			super.keyPressed(event);
			return true;
		}
		if (event != null && editingPresetId != null) {
			if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
				commitInlineRename();
				return true;
			}
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				cancelInlineRename();
				return true;
			}
		}
		if (embeddedMode && event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			return false;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
		if (PresetLibraryKeybindController.handleKeyReleased(this, event)) {
			return true;
		}
		if (blockPropertiesModal.active()) { super.keyReleased(event); return true; }
		return super.keyReleased(event);
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		PresetLibraryImportExport.onFilesDrop(this, paths);
	}

	void setStatus(String message, int color) {
		this.statusMessage = message != null ? message : "";
		this.statusColor = color;
		this.statusMessageUntilMs = System.currentTimeMillis() + 4000L;
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}

	@Override
	public void onClose() {
		closeToParent();
	}
}
