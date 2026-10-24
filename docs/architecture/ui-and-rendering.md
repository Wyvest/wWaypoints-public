# UI, labels, rendering, and input

Read this for screens, label appearance, block highlights, input, or wWorld Map integration.
Start with the [root map](../../CODEBASE.md) and [working rules](../../CONTRIBUTING.md).
Shared domain/persistence behavior belongs in [data and storage](data-and-storage.md).

## Screen ownership

Screens and their package-private helpers live in `src/client/java/com/wwaypoints/client/screen`.
Root screens coordinate lifecycle, navigation, rendering/input dispatch, and transitions;
extend the responsibility-specific helper for page content or mutation behavior.

| Entry point | Responsibility boundaries |
| --- | --- |
| [`WaypointListScreen`](../../src/client/java/com/wwaypoints/client/screen/WaypointListScreen.java) | `WaypointList*` helpers own tree rows, selection, scroll/layout caches, drag/drop, fields/details, menus, rendering, and undo. |
| [`SettingsScreen`](../../src/client/java/com/wwaypoints/client/screen/SettingsScreen.java) | `Settings*Page`, lifecycle/navigation/render coordinators, search, row controls, and composer helpers own page behavior. |
| `PresetLibraryScreen` | Preset selection/management with preset actions and library import/export helpers. |
| `TemplateEditorScreen` | Relative-structure editing with render/preview helpers and template services. |
| `ImportExportScreen` | Import/export flow, decisions, and data-service delegation. |
| `WaypointShareScreen` | One-time recipients and local/durable folder sharing flows with focused sharing helpers. |

`WaypointListMutationPolicy` gates Party/durable-folder edits at both previews and mutation boundaries.
Folder-drop validity uses the manager's non-mutating `canAddMemberToFolder`, also enforced on add.
`WaypointListHoverDistance` is shared by list/map rows; folders and unrelated dimensions have no distance.
Keep editor undo, selection, layout invalidation, and persistence in step with a mutation.

`Ui*` classes supply theme, buttons, sliders, dropdowns, viewport controls, texture buttons,
animation, tooltips, and popups. Reuse existing assets and native integer raster sizes.
`ScreenPopupHost` initializes hosted screens through vanilla `Screen.init(...)` and forwards
attach/detach lifecycle while retaining the visible parent for nested popups.
Window resizing propagates through that parent chain before rebuilding the active popup.
Modal rendering uses `GuiCompat.beginOverlay` before the backdrop to flush parent batches
and preserve the legacy GUI depth boundary.

`UiToast` holds up to four expiring, topic-scoped notices: a newer state replaces its
own topic without erasing unrelated invitations or restrictions. `UiToastRenderer`
draws popup-style cards with titles, wrapped bodies and existing 16-pixel UI assets,
respecting animation preferences. Standard cards match vanilla's 230 x 56 multiline
toast size, with compact paragraph gaps; longer text expands without clipping.
Registered `ToastOverlayMixin` draws once after
vanilla's toast pass in gameplay and menus, below its highest occupied slot. Reading
the slot extent also covers multiline toasts and gaps left by expired notices.
Notices never take focus or input.

Settings search collection must be read-only: `SettingsComposerPanelBuilder` indexes static
entries before mutable composition preparation. `FactoryResetService` and settings reset
helpers delete owned data before rebuilding defaults/presets; failed deletion must not silently
write fresh defaults over a partial reset.

`SettingsSectionController` owns card disclosure and reflow across ordinary
settings pages, including extension pages. Full-width headers accept clicks and Enter/Space;
All animates height, while Reduced/None snap layout. Captured controls retain their identity
through folding, clipped controls lose input/focus, and search jumps expand the owning section.
`ModConfig.collapsedSettingsSections` persists page/section/occurrence keys through the existing
config save and import/export flow; search jumps also clear the matching saved collapse state.
Preset libraries, templates, and both Label Stylist layouts retain their specialized controls.

## Label model and resolution

`WaypointLabelAnchor` shares base positions, model bounds, configured height resolution and dynamic
player-eye height between the HUD and the optional wWorld Map adapter. Label height must not change
the stored waypoint position or ground-level actions.

The modern label type is `Waypoint.LabelType.STYLIST`. Serialized `TEXT`, `ICON`, and
`INITIAL` values remain compatibility inputs; removing them requires a deliberate migration.
`label/compose/LabelComposition` owns ordered icon, text, distance, and shape layers plus
group offset. Elements/`ElementStyle` own visibility, transforms, appearance, and angle rules.
`label/preset/LabelGlobals` holds whole-label behavior and scale curves.

[`LabelPresetStore`](../../src/client/java/com/wwaypoints/client/label/preset/LabelPresetStore.java)
is the registry authority. `WaypointLabelPresetService` applies preset IDs, composition, and
block properties; default application copies composition but clears waypoint globals.
Detached edits can create per-waypoint snapshots. Do not assume every preset property is
either always copied or always live.

[`LabelPresetResolver`](../../src/client/java/com/wwaypoints/client/label/preset/LabelPresetResolver.java)
centralizes the distinction:

- Stored composition prefers the waypoint snapshot, then special-feature appearance,
  source preset, type-default preset, and global config fallback.
- Stored globals prefer waypoint globals, then special-feature globals, source preset,
  and type-default preset globals.
- Scale-curve resolution deliberately prefers source-preset globals over a waypoint's
  stored globals so preset curve changes can propagate to bound waypoints.
- Effective display resolution can apply receiver-only appearance via
  `ReceivedLabelAppearanceService`; persistence/transport use canonical stored appearance.

Primary Label Stylist means `SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST` for global/default
editing. Secondary Label Stylist means `SettingsScreen.waypointLabelStylist(...)` and
`detachedStylistActive()` for a specific waypoint. Changes to preset application, colors,
reset, block properties, preview, and undo must work in both modes.

## HUD label pipeline

[`WaypointOverlayLabelRenderer`](../../src/client/java/com/wwaypoints/render/WaypointOverlayLabelRenderer.java)
selects visible items, projects camera-relative positions into the HUD, resolves fade/scale,
and dispatches label drawing/focus behavior. `WaypointOverlayFocusState` owns selection/focus state.
`LabelProjection` and `LabelScaleMath` keep projection/scaling math shared.
The renderer uses the render manager, including projected dimensions, rather than baking HUD
coordinates into stored waypoints. Labels must update with the camera every frame.
With `useBlockModel`, `WaypointLabelAnchor` uses the highlight shape cache's live/stored
bounds: horizontal union center and highest model top, retaining the existing unit-cube
height-offset clearance. Collapsed groups average those member anchors; dynamic Y
and coordinate-based visibility/fade rules remain independent of model anchoring.
`GnetumCompat` disables optional Gnetum caching for this HUD element through its own API;
without that mod it is a no-op.

`render/LabelCompositionRenderer` coordinates layout and draw helpers:
`LabelCompositionLayoutEngine`, `LabelCompositionDrawEngine`, `LabelCompositionIconDraw`,
and `LabelCompositionShapeDraw`. `TextInkMetrics`/`TextInkBounds` measure visible glyph bounds;
font advance/line height are fallback spacing, not visible pixels.
`FirstLetterIconMath` and `ShapeMaskRenderer` own first-letter/mask geometry.

`WaypointLabelGraphics` delegates item resolution/clipping to vanilla.
Modern submitted-item alpha uses `GuiItemAlphaCaptureMixin`/`GuiRendererItemAlphaMixin`;
older targets use `LegacyItemAlphaRenderer`/`LegacyItemAlphaComposite` with a reusable target.
Do not increase Minecraft's global GUI item-atlas base size to improve one label: its
native texel/output relationship is shared by all items and enchantment glint.
Texture source regions and output dimensions remain distinct in the GUI compatibility facades.

## World highlight pipeline

[`WaypointWorldRenderer`](../../src/client/java/com/wwaypoints/client/WaypointWorldRenderer.java)
renders block fills, outlines, and connections through loader/version world callbacks.
It separates ordinary depth-tested, transparent-host, and through-wall passes.
`GameRendererPostCompositeFillMixin` supplies a post-Iris composite fill path.
`WaypointSettingsResolver` supplies global/per-waypoint effective values.
Labels render later in the HUD; changing visibility, fade, collapse, or dimension projection
requires checking both pipelines.

`BlockModelHighlightGeometry`/`BlockModelShape` capture and cache voxel/model bounds.
`BlockModelClumpBoundary` and `ClumpModelOutline` resolve actual model unions and contours;
`ClumpInteriorSupports` removes only fully enclosed matching support legs.
`ClumpCubeHighlightGeometry` handles cube-clump geometry.
`WorldBlockIconService` and the screen icon helpers resolve block icons separately from geometry.

Version glue belongs in `compat`, native loader adapters, and narrow mixins:

- `CompatVertex` finalizes legacy vertices; `WaypointBlockRenderTypes` resolves legacy
  line-render-type width versus modern per-vertex width.
- `RenderPipelineBuilderCompat` supplies depth comparison/bias, including reversed depth.
- `WaypointLateWorldRenderer` and `LevelRendererLateWaypointMixin` retain the 26.2 late
  frame-graph geometry path; preserve submission timing and GPU buffer cleanup.
- Fabric callbacks change across supported releases; registering a manager alone does
  not register a render hook. Forge pose contracts also vary by target.

Check native adapters and focused compatibility tests before moving a render callback or
changing matrices, pipelines, batching, or descriptors. Rendering bugs can be silent.
The opt-in `dev/bug-reports/WWP-BR116` fixture documents one 26.2 comparison workflow;
it is not production behavior or a mandatory step for every rendering change.

## Coordinates, tooltips, and native input

`UiScale`, `CompatScreen`, `InputCompat`, and screen coordinators translate native input
into logical menu coordinates. Keep logical hit tests separate from screen-space tooltip anchors.
`GuiCompat.tooltip` receives actual screen mouse coordinates after restoring the menu pose;
`LegacyGuiTooltip` preserves vanilla's final tooltip pass on older targets.
Verify changed hover text at non-1.0 menu scale and near the right/bottom edges.

`LegacyGuiTextureBlit` scopes blending/tint for older native blits; scissor compatibility
accounts for pose transforms and loader module boundaries. Use existing wrappers.
`SdlInputCompat`, `GLFW26`, `NumericKeyInput`, and `NativeFileDialogCompat` adapt 26.3
SDL input/dialogs while retaining older native behavior and persisted key names.

Keybinding guards, Toggle Sneak and server feature-policy ownership are covered in
[runtime and integrations](runtime-and-integrations.md). UI controls display effective
restriction state without rewriting player preferences; input/render boundaries also
enforce policy, so disabled controls alone are insufficient.

## Public integration and verification pointers

`SettingsExtensions`, `ScreenPopupHost`, shared public UI controls, and `WaypointMapListPanel`
are intentional wWorld Map integration surfaces. `WaypointWorldRenderer.renderDefault(...)`
is also a deliberate mixin target. Keep wWaypoints functional without wWorld Map installed.

Focused tests under `src/test/java/com/wwaypoints` include:

- `render/WaypointOverlayLabelRendererTest`, `render/WaypointLabelAlphaCompatibilityTest`.
- `client/WaypointLineWidthContractTest`, `client/ItemAtlasResolutionCompatibilityTest`,
  `client/BlockModelClumpBoundaryTest`, `client/ClumpModelOutlineTest`, `client/ClumpInteriorSupportsTest`.
- `client/screen/WaypointListHitGeometryTest`, `client/screen/WaypointListMutationPolicyTest`,
  `client/screen/SettingsComposerPanelBuilderContractTest`, `client/FactoryResetServiceTest`.
- `client/compat/LegacyGuiTooltipCompatibilityTest`, `client/compat/SdlInputCompatibilityTest`,
  `client/KeybindModifierGuardTest`, `client/ToggleSneakUseItemMixinCompatibilityTest`.

Automated contracts/compilation do not prove visual appearance. Follow the runtime workflow
in `CONTRIBUTING.md`, and report launches separately from actual visual/hands-on checks.
