package com.wwaypoints.dev.nativerender;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.wwaypoints.client.compat.CompatScreen;
import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.label.compose.ShapeElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Measured native label operations on a known background, outside production artifacts. */
public final class NativeOpacityScreen extends CompatScreen {
    private static final int[] ALPHAS = {0, 3, 128, 255};
    private static final String[] KINDS = {"grass-item", "diamond-item", "black-triangle", "white-glyph"};
    private static final int BACKGROUND = 0xFF808080;
    private static final Class<?> LABEL_GRAPHICS = nativeClass("com.wwaypoints.render.WaypointLabelGraphics");
    private static final Class<?> SHAPE_MASK = nativeClass("com.wwaypoints.render.ShapeMaskRenderer");
    private final ItemStack grass = new ItemStack(Items.GRASS_BLOCK);
    private final ItemStack diamond = new ItemStack(Items.DIAMOND);

    public NativeOpacityScreen() {
        super(Component.literal("Native parity opacity fixture"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GuiCompat.beginOverlay(graphics);
        graphics.fill(0, 0, width, height, 0xFF202020);
        Minecraft client = Minecraft.getInstance();
        for (int column = 0; column < ALPHAS.length; column++) {
            int x = left() + column * 64;
            graphics.drawString(client.font, Integer.toString(ALPHAS[column]), x + 8, top() - 11, 0xFFFFFFFF, false);
            for (int row = 0; row < KINDS.length; row++) {
                int y = top() + row * 48;
                graphics.fill(x, y, x + 48, y + 40, BACKGROUND);
                GuiCompat.pose(graphics).pushMatrix();
                try {
                    if (row < 2) {
                        GuiCompat.pose(graphics).translate(x + 8, y + 4);
                        GuiCompat.pose(graphics).scale(2, 2);
                        NativeParityAccess.invoke(LABEL_GRAPHICS, "renderItemWithAlpha",
                            new Class<?>[]{graphics.getClass(), Minecraft.class, ItemStack.class, int.class, int.class, int.class},
                            graphics, client, row == 0 ? grass : diamond, 0, 0, ALPHAS[column]);
                    } else if (row == 2) {
                        GuiCompat.pose(graphics).translate(x + 24, y + 20);
                        NativeParityAccess.invoke(SHAPE_MASK, "drawShapeMaskBlit",
                            new Class<?>[]{graphics.getClass(), ShapeElement.Type.class, float.class, float.class,
                                float.class, float.class, int.class},
                            graphics, ShapeElement.Type.TRIANGLE, 32F, 32F, 0F, 0F, ALPHAS[column] << 24);
                    } else {
                        NativeParityAccess.invoke(LABEL_GRAPHICS, "drawCenteredStringScaled",
                            new Class<?>[]{graphics.getClass(), Font.class, String.class, int.class, int.class,
                                int.class, int.class, float.class},
                            graphics, client.font, "W", x + 24, y + 20,
                            (ALPHAS[column] << 24) | 0xFFFFFF, 0, 2F);
                    }
                } finally {
                    GuiCompat.pose(graphics).popMatrix();
                }
            }
        }
    }

    public JsonObject layout() {
        JsonObject layout = new JsonObject();
        layout.addProperty("logicalWidth", width);
        layout.addProperty("logicalHeight", height);
        layout.addProperty("backgroundRgb", BACKGROUND & 0xFFFFFF);
        JsonArray cells = new JsonArray();
        for (int row = 0; row < KINDS.length; row++) {
            for (int column = 0; column < ALPHAS.length; column++) {
                JsonObject cell = new JsonObject();
                cell.addProperty("kind", KINDS[row]);
                cell.addProperty("alpha", ALPHAS[column]);
                cell.addProperty("x", left() + column * 64);
                cell.addProperty("y", top() + row * 48);
                cell.addProperty("width", 48);
                cell.addProperty("height", 40);
                cells.add(cell);
            }
        }
        layout.add("cells", cells);
        return layout;
    }

    private int left() { return Math.max(0, (width - 240) / 2); }
    private int top() { return Math.max(14, (height - 184) / 2); }

    private static Class<?> nativeClass(String name) {
        try {
            return Class.forName(name, false, NativeOpacityScreen.class.getClassLoader());
        } catch (ClassNotFoundException failure) {
            throw new IllegalStateException("Missing production renderer " + name, failure);
        }
    }
}
