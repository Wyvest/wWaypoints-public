package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class SettingsRowReverts {
    static final int LABEL_SPACE = 24;
    private SettingsRowReverts() { }

    static boolean supports(AbstractWidget widget) {
        return widget instanceof DefaultSetting setting && setting.hasDefault();
    }

    static SettingsContentLayout.RowLayout reserveLabelSpace(SettingsContentLayout.RowLayout row, boolean reserve) {
        return !reserve ? row : new SettingsContentLayout.RowLayout(row.pad(), row.innerX(), row.innerW(),
            row.gap(), Math.max(1, row.labelW() - LABEL_SPACE), row.controlX(), row.controlW(), row.stackControl());
    }

    static SettingsRevertButton besideLabel(AbstractWidget owner, DefaultSetting setting, String label,
        int labelX, int labelY, int renderedLabelWidth) {
        // The native asset has one transparent top row. Align its visible pixels with the
        // label, leaving four pixels between the text and the icon rather than two gaps.
        return new SettingsRevertButton(owner, setting, label, labelX + renderedLabelWidth, labelY - 5);
    }

    static void add(SettingsScreen screen, AbstractWidget owner, String label) {
        if (!supports(owner) || screen.searchIndexingMode) return;
        add(screen, owner, (DefaultSetting) owner, label);
    }

    static void add(SettingsScreen screen, AbstractWidget owner, DefaultSetting setting, String label) {
        if (screen.searchIndexingMode || screen.screenFont() == null) return;
        RowText row = screen.rowTexts.stream().filter(r -> java.util.Objects.equals(r.label, label))
            .reduce((previous, current) -> current).orElse(null);
        if (row == null) return;
        Font font = screen.screenFont();
        int metaLines = row.meta == null || row.meta.isBlank() ? 0 : font.split(Component.literal(row.meta), Math.max(1, row.w)).size();
        Component source = row.labelComponent != null ? row.labelComponent : Component.literal(label != null ? label : "");
        int labelWidth = font.width(SettingsRowTextRenderer.fitLabel(font, source, row.w));
        SettingsRevertButton button = besideLabel(owner, setting, label, row.x,
            row.y + SettingsRowTextRenderer.labelOffset(metaLines), labelWidth);
        screen.addSettingsWidget(button);
        screen.putTip(button, "Reset to default");
        SettingsContentRows.bindContentWidgetActive(screen, button,
            () -> owner.active && setting.differsFromDefault());
    }
}
