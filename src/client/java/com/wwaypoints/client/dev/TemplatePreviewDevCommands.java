package com.wwaypoints.client.dev;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.util.Locale;

/** Registers only local template-preview experiments beneath the existing gated /dev root. */
final class TemplatePreviewDevCommands {
    private TemplatePreviewDevCommands() { }

    static <S> LiteralArgumentBuilder<S> branch() {
        var root = LiteralArgumentBuilder.<S>literal("templatepreview");
        for (var mode : TemplatePreviewDevState.Mode.values()) {
            if (mode == TemplatePreviewDevState.Mode.CUSTOM) continue;
            root.then(LiteralArgumentBuilder.<S>literal(mode.name().toLowerCase(Locale.ROOT))
                .executes(ctx -> { TemplatePreviewDevState.setCamera(mode); return 1; }));
        }
        root.then(LiteralArgumentBuilder.<S>literal("angle")
            .then(RequiredArgumentBuilder.<S, Double>argument("yaw", DoubleArgumentType.doubleArg(-360, 360))
                .then(RequiredArgumentBuilder.<S, Double>argument("pitch", DoubleArgumentType.doubleArg(0, 90))
                    .executes(ctx -> {
                        TemplatePreviewDevState.setAngle(DoubleArgumentType.getDouble(ctx, "yaw"), DoubleArgumentType.getDouble(ctx, "pitch"));
                        return 1;
                    }))));
        root.then(LiteralArgumentBuilder.<S>literal("labels")
            .then(LiteralArgumentBuilder.<S>literal("on").executes(ctx -> { TemplatePreviewDevState.setLabels(true); return 1; }))
            .then(LiteralArgumentBuilder.<S>literal("off").executes(ctx -> { TemplatePreviewDevState.setLabels(false); return 1; })));
        root.then(LiteralArgumentBuilder.<S>literal("reset").executes(ctx -> { TemplatePreviewDevState.reset(); return 1; }));
        return root;
    }
}
