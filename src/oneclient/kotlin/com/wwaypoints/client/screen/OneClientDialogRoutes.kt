package com.wwaypoints.client.screen

// Native routes for the dialogs port: every classic modal below opens as a design-ui dialog (or
// window) over the screen it was opened from, and performs the same callbacks as the classic one.

internal fun registerDialogRoutes() {
    OneClientRoutes.register(StyledConfirmPopupScreen::class.java) { OneClientConfirmDialog(it) }
    OneClientRoutes.register(NumericInputScreen::class.java) { OneClientNumericDialog(it) }
    OneClientRoutes.register(RangeInputScreen::class.java) { OneClientRangeDialog(it) }
    OneClientRoutes.register(SimpleNameInputScreen::class.java) { OneClientNameDialog(it) }
    OneClientRoutes.register(CreateExitConfirmScreen::class.java) { OneClientCreateExitDialog(it) }
    OneClientRoutes.register(ImportDecisionScreen::class.java) { OneClientImportDecisionDialog(it) }
    OneClientRoutes.register(PresetDeleteConfirmScreen::class.java) { OneClientPresetDeleteDialog(it) }
    OneClientRoutes.register(WaypointCreateMenuScreen::class.java) { OneClientCreateMenuDialog(it) }
    OneClientRoutes.register(ImportFromWorldScreen::class.java) { OneClientImportWorldWindow(it) }
    OneClientRoutes.register(HopliteAppearanceScreen::class.java) { OneClientHopliteWindow(it) }
}
