# UI, labels, rendering, and input

Read this for screens, label appearance, block highlights, input, or wWorld Map integration.
Start with the [root map](../../CODEBASE.md) and [working rules](../../CONTRIBUTING.md).
Shared domain/persistence behavior belongs in [data and storage](data-and-storage.md).

## Screen ownership

Root screens coordinate lifecycle, navigation, rendering/input dispatch, and transitions;
extend the responsibility-specific helper for page content or mutation behavior.

| Entry point | Responsibility boundaries |
| --- | --- |
| [`WaypointListScreen`](../../src/client/java/com/wwaypoints/client/screen/WaypointListScreen.java) | `WaypointList*` helpers own tree rows, selection, scroll/layout caches, drag/drop, fields/details, menus, rendering, and undo. |
| [`SettingsScreen`](../../src/client/java/com/wwaypoints/client/screen/SettingsScreen.java) | `Settings*Page`, lifecycle/navigation/render coordinators, search, row controls, and composer helpers own page behavior. |
| `PresetLibraryScreen` | Preset management, account sending and requests. `PresetBlockPropertiesActions` shares bulk edits; `BlockPropertiesEditSession` persists live slider edits on release/close. |
| `TemplateEditorScreen` | Relative-structure editing with render/preview helpers and template services. |
| `SettingsImportPage` | Data controls; `SettingsBackupActions` owns backup/restore and `SettingsResetActions` both resets, while `ImportFromWorldScreen` owns saved-world copying. |
| `WaypointShareScreen` | One-time recipients and local/durable folder sharing flows with focused sharing helpers. |

`WaypointListMutationPolicy` gates Party/durable-folder edits at both previews and mutation boundaries.
Folder-drop validity uses the manager's non-mutating `canAddMemberToFolder`, also enforced on add.
`WaypointListHoverDistance` is shared by list/map rows; folders and unrelated dimensions have no distance.
Keep editor undo, selection, layout invalidation, and persistence in step with a mutation.

`ImportUiChrome` shares regular-weight frames and inherits the visible parent's scale.
Backup restore applies the setup immediately through `LiveBackupRestore` with recovery/rollback; templates retain file exchange and presets use account sharing.
`XaeroImportSession` owns usable-source selection, request generations and scan/import outcomes;
zero-count sources expose no form. `XaeroImportScreen` coordinates the flow, while
`XaeroImportAppearance` builds inline optional rows and `XaeroFormViewport` scrolls them
without changing text scale or footer geometry. Rebuilds retain field state/focus.
Saved-world selection supports mouse/arrow keys; empty/error states expose recovery actions.
Import services retain ownership of data mutation.

`Ui*` classes supply theme, buttons, sliders, dropdowns, viewport controls, texture buttons,
animation, tooltips, and popups. Reuse existing assets and native integer raster sizes.
`UiKeyActivation` centralizes action keys. Dropdowns stage arrow-key choices while open,
commit with Enter/Space and cancel on Escape/focus loss. Buttons, icon buttons and toggles
support focused activation; icon pickers accept the first search match on Enter.

`ScreenPopupHost` initializes hosted screens through vanilla `Screen.init(...)` and forwards
attach/detach lifecycle while retaining the visible parent for nested popups.
Window resizing propagates through that parent chain before rebuilding the active popup.
Dropdown edge placement uses the innermost popup's logical dimensions, keeping its
rendered menu and input bounds in the same coordinate space at custom menu scales.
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

Preferences > Notifications is built by `SettingsNotificationsPage`. `NotificationPreferences`
owns topic visibility and one shared 1?30 second popup duration, defaulting to 3 seconds.
`UiToast` filters presentation centrally; sharing delivery, polling and acknowledgement
continue when notices are hidden. Only popup notification categories appear here; ordinary
menu status text and chat/actionbar feedback retain their original behavior and timing.
The tab's generated monochrome bell is a native 16 x 16 transparent raster asset.
Each notification switch has a compact play button that triggers `NotificationPreview`'s
local sample, including while muted, without changing preferences or sharing state.

`SettingsNavigationModel` defines direct destinations grouped into Preferences, Waypoints,
Integrations and Data. Hoplite belongs to Preferences; Integrations contains only extension-provided pages, and an extension may name its own group heading instead (`SettingsExtensions.register(id, group, ...)`). General includes the Interface section; Sharing includes Shared folders. The retired editor-customization page is absent from navigation/search; existing
non-Stylist waypoint editing retains its legacy saved preference. Data has one combined destination for backups, imports, saves and resets. `SettingsSidebarViewport`
scrolls independently, clips navigation input and rendering, and reveals newly selected pages.
The preset library and primary Label Stylist keep their specialized content layouts. Popup
label editors (preset, per-waypoint and special labels) use a compact centered frame with
full-width composer content and no settings sidebar; detached data editing retains its own lifecycle.
Search routes all data results to the combined Data page; Waypoint Presets and its editor properties are excluded from indexing and search scopes.
Settings use a centered, permanently windowed frame with sidebar search, a fixed breadcrumb,
one pane divider, and accent section titles close to their row cards. Option labels are bold
with separately spaced, subdued descriptions; measurement and rendering share the same text gap. Sidebar icons reuse the
established native 16-pixel gear, keyboard and import textures, with the existing paper airplane for Sharing and a monochrome Hoplite helmet
(asset provenance under `dev/assets/settings-icons`). Templates skip search indexing and initialize
row positions
without replaying entry movement; the main waypoint window has its own title-bar close action.

Settings search collection must be read-only: `SettingsComposerPanelBuilder` indexes static
entries before mutable composition preparation. `FactoryResetService` and settings reset
helpers delete owned data before rebuilding defaults/presets; failed deletion must not silently
write fresh defaults over a partial reset.

Row labels reserve space for an adjacent `SettingsRevertButton`, visible only when its
`DefaultSetting` differs from the default. Reverts use each control's normal mutation/save
handler; restricted toggles compare saved preferences separately from effective display.
The native reset icon gains a padded hover background without shifting labels or controls.
`SettingsComposerDefaults` resolves preset origins, source presets and special-label defaults
for row resets in each Stylist mode. The waypoint menu and main settings share scale and frame bounds through `UiMenuFrameLayout`. The Settings shortcut respects opening-animation preferences; Back (or Escape) returns to that menu, while Close exits to gameplay. All-settings reset remains in Data, preserving saved data and using the same three-second hold countdown as factory reset.

Sections are always expanded; stored `ModConfig.collapsedSettingsSections` keys are inert
compatibility data. `SettingsShellRenderer` owns section card geometry. Standalone and paired switches share the
far-right edge, with compact pencil menu buttons immediately to their left. `SettingsExtrasPage`
owns Extras: its isolated master card keeps the switch anchored; while off, only the opt-in and padded red warning appear. Enabling hides the warning and reveals a separate options card. Keybinds omits its Extras section while off. Extras
contains Hold Sneak and Toggle Sneak bindings, then a card-integrated Advanced row; `SettingsToggleSneakDisclosure` owns its animated reveal, scroll bounds and hidden-input gating.
Search indexes collapsed Advanced options only while Extras is enabled and expands Advanced on navigation; Keybinds links open the inline controls. Search presents all
ranked matches as standard clickable rows grouped by destination, with compact arrow actions
and a scope filter. Short queries match word prefixes rather than description substrings. Enter
opens the best match while the search field has focus; Escape clears the query. Search deduplicates menu shortcuts and navigates to the owning control rather than building
a second inline editor. The preset library uses responsive name/preview/action geometry shared by standalone and embedded
library views; narrow rows place actions below the name to preserve readable labels. Embedded
preset and template cards share the content gutter. `TemplateStructureModel` reads stored block
and clump offsets and captured shape boxes. `TemplateStructureCamera` defaults to yaw 130,
pitch 25, with labels off; its optional automatic mode uses top-down for a single Y layer
or scores oblique angles for separation and fit. `TemplateStructureDrawing` unions
coplanar faces into translucent shapes with antialiased outlines; `TemplateStructureRaster` creates
bounded high-resolution thumbnails without a loaded world. `TemplateStructurePreview` caches
geometry and GPU textures, releasing invalidated/evicted textures. Large structures aggregate the full
extent. Template cards center their controls, separate bold names from subdued dimensions, and
use `TemplateGroupPresetPicker` for immediate group-preset selection in both list surfaces.
Its dropdown options show fitted live compositions through `LabelPresetPreviewRenderer`, shared
with preset library cards; each option uses the actual group name, color and icon while
library cards retain their generic samples. Preset names remain separate from samples.
`PresetLibraryBlockPreviewRenderer` reads effective block opacity/color and caches bounded antialiased cube thumbnails from `PresetLibraryBlockPreviewRaster` at the current GUI/menu display scale, scaling the configured outline weight with the cube so resizing preserves its proportions without enlarged logical-pixel scanlines.
`UiActionContent` centers native icons and text for action buttons/dropdown headers.
`TemplateStructureLabels` projects up to four cached member label styles over the expanded
structure, including block-only members without changing saved visibility. The group label
belongs only to an explicitly collapsed preview. Camera experiments use launch-only
`TemplatePreviewDevState`; the command reference is in `dev/README.md`.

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
  source preset, and global config fallback.
- Stored globals prefer waypoint globals, then special-feature globals and source-preset
  globals. There is no per-type creation-default fallback.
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

## OneClient native windows

With Match OneClient on (`OneConfigSettingsEntry.nativeUi()`), classic screens are swapped for
design-ui windows in `src/oneclient/kotlin` (built by `gradle/oneclient-compose.gradle.kts`).
`MinecraftNativeScreenRouteMixin` on `Minecraft.setScreen` asks `NativeScreenRoutes`, which
`OneClientRoutes.register` fills per classic screen class; a route may return null to keep
classic (e.g. embedded mode). On Fabric the mixin list is generated by
`build.mixin-resources.gradle.kts`, so new client mixins must be added there too. Classic
screens keep their own skin and are never recolored; native windows keep classic sizes via
the shared dp-per-classic-unit helpers and reuse classic models/services for all writes.

Game-drawn content (label preset previews) goes through `McPreviewOverlay` in
`OneClientWindowScreen`: Compose boxes record clipped window bounds and the overlay draws them
with `GuiGraphics` after the Compose pass; `McPreviewLayer` hides lower slots while a dialog
is open. Item icons use polycompose `McItemIcon` inside the Compose pass instead. `UiToast`
forwards notices to OneConfig notifications through an installed sink while native UI is on.

## Coordinates, tooltips, and native input

`UiScale`, `CompatScreen`, `InputCompat`, and screen coordinators translate native input
into logical menu coordinates. Keep logical hit tests separate from screen-space tooltip anchors.
`GuiCompat.tooltip` receives actual screen mouse coordinates after restoring the menu pose;
`LegacyGuiTooltip` preserves vanilla's final tooltip pass on older targets.
Verify changed hover text at non-1.0 menu scale and near the right/bottom edges.
`UiDropdownPointer` retains logical menu coordinates while hiding the pointer from background
rendering. `UiDropdown` captures input through its closing animation; screen controllers route
clicks/scrolls before field commits or navigation, and cancel background drags on release.
`PresetLibraryDropdownInput` applies the same policy to legacy remapping menus. Tooltip queues
suppress background tooltips during capture while retaining vanilla placement and appearance.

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
