package com.wwaypoints.client.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.WaypointTemplates
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.popupSurface
import org.polyfrost.design.ui.components.selectableRow
import org.polyfrost.design.ui.components.transparencyCheckerboard
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.max
import kotlin.math.min

// Template structure thumbnails and the per-row group preset picker of the OneClient Template
// Editor. The geometry and drawing come from the classic TemplateStructure* code; only the
// painting and the popup are Compose.

private class Thumb(val members: Any?, val group: Any?, val count: Int, val size: Int, val image: ImageBitmap?, val empty: Boolean)

/** A few recent thumbnails, so scrolling the list does not redraw the structures. */
private val thumbs = object : LinkedHashMap<WaypointTemplates.Template, Thumb>(16, .75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<WaypointTemplates.Template, Thumb>?) = size > 32
}

private fun thumbFor(template: WaypointTemplates.Template, pixels: Int): Thumb {
    val count = template.members?.size ?: 0
    val cached = thumbs[template]
    if (cached != null && cached.members === template.members && cached.group === template.group && cached.count == count && cached.size == pixels) {
        return cached
    }
    val model = TemplateStructureModel.build(template)
    val image = if (model.boxes().isEmpty()) null else runCatching {
        PolyBitmap.fromAwt(TemplateStructureDrawing.draw(model.boxes(), pixels)).asComposeImageBitmap()
    }.getOrNull()
    return Thumb(template.members, template.group, count, pixels, image, model.boxes().isEmpty()).also { thumbs[template] = it }
}

/** The classic preview box: checkerboard, outline and the stored structure drawn from above. */
@Composable
internal fun TemplateStructureThumbnail(template: WaypointTemplates.Template, modifier: Modifier = Modifier) {
    val theme = PolyTheme.current
    Box(
        modifier.transparencyCheckerboard(8.dp).border(1.dp, theme.borderColor, theme.shapes.small).clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
            val pixels = max(64, min(TemplateStructureRaster.MAX_SIZE, min(constraints.maxWidth, constraints.maxHeight) * 2))
            val revision = OneClientPages.revision.intValue
            val thumb = remember(template, template.members, template.group, pixels, revision) { thumbFor(template, pixels) }
            val image = thumb.image
            if (thumb.empty) Text("Empty", color = theme.mutedText, style = PolyTheme.typography.small)
            else if (image != null) {
                Image(BitmapPainter(image, filterQuality = FilterQuality.Medium), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
    }
}

/** Presets offered for a template group, as `TemplateGroupPresetPicker.create` lists them. */
internal fun templatePresetChoices(template: WaypointTemplates.Template): Pair<List<LabelPreset>, LabelPreset?> {
    val choices = ArrayList<LabelPreset>(LabelPresetStore.visiblePresets().filterNotNull())
    if (choices.isEmpty()) choices.addAll(LabelPresetStore.myPresets().filterNotNull())
    val selected = LabelPresetStore.findById(template.group?.sourcePresetId) ?: LabelPresetStore.defaultPreset()
    if (selected != null && !choices.contains(selected)) choices.add(0, selected)
    return choices to selected
}

/**
 * The row's icon-only "Group preset" picker: choosing a preset applies it to the template group at
 * once through `WaypointTemplates.updateGroupSettings`, exactly like the classic dropdown.
 */
@Composable
internal fun TemplateGroupPresetButton(template: WaypointTemplates.Template, changed: () -> Unit) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    AnchoredPopupButton("layers", "Group preset", style = IconButtonStyle.Framed, size = ControlSize.Compact) { close ->
        val (choices, selected) = remember(template, template.group) { templatePresetChoices(template) }
        Column(
            Modifier.width(260.dp).popupSurface().padding(spacing.s),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text("Group preset", color = theme.textColorSecondary, style = PolyTheme.typography.small, modifier = Modifier.padding(horizontal = spacing.s, vertical = spacing.xs))
            ScrollContainer(rememberScrollState(), Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    for (preset in choices) {
                        val isSelected = preset === selected || (selected?.id != null && selected.id == preset.id)
                        Row(
                            Modifier.fillMaxWidth()
                                .selectableRow(isSelected, {
                                    val id = preset.id
                                    if (id != null) {
                                        WaypointTemplates.updateGroupSettings(template.name, TemplateGroupPresetPicker.withPreset(template.group, id))
                                        TemplateStructurePreview.invalidate(template)
                                        changed()
                                    }
                                    close()
                                }, preset.name ?: "Preset")
                                .padding(spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.m),
                        ) {
                            PresetPreviewBox(preset, Modifier.size(88.dp, 34.dp))
                            Text(
                                preset.name?.takeIf { it.isNotBlank() } ?: "Preset", Modifier.weight(1f),
                                color = theme.textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, legacyFormatting = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
