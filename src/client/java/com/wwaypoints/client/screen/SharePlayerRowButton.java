package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
//? if <26.1 || fabric
import net.minecraft.client.gui.components.PlayerFaceRenderer;
//? if >=26.1 && (neoforge || forge)
//import com.wwaypoints.client.compat.PlayerFaceRenderer26;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
//? if >=1.20.2
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.network.chat.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.BooleanSupplier;

final class SharePlayerRowButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private static final int FACE_SIZE = 24;
	private static final int SELECT_BOX_SIZE = 14;

	private final String username;
	private final BooleanSupplier selected;
	private final Runnable onPress;

	SharePlayerRowButton(int x, int y, int width, int height, String username, BooleanSupplier selected, Runnable onPress) {
		super(x, y, width, height, Component.literal(username != null ? username : ""));
		this.username = username != null ? username : "";
		this.selected = selected;
		this.onPress = onPress;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			if (onPress != null) onPress.run();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int width = getWidth();
		int height = getHeight();
		boolean chosen = selected != null && selected.getAsBoolean();
		int background = chosen ? 0x80304462 : (isHovered ? 0x701D2630 : 0x5015191F);
		int border = chosen ? 0xFF4DA3FF : (isHovered ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);

		graphics.fill(x, y, x + width, y + height, background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
		if (chosen) graphics.fill(x, y, x + 2, y + height, 0xFF4DA3FF);

		int faceX = x + 8;
		int faceY = y + (height - FACE_SIZE) / 2;
		renderPlayerFace(graphics, faceX, faceY);
		graphics.drawString(Minecraft.getInstance().font, Component.literal(username), faceX + FACE_SIZE + 10,
			y + (height - Minecraft.getInstance().font.lineHeight) / 2 + 1, active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);

		int boxX = x + width - 10 - SELECT_BOX_SIZE;
		int boxY = y + (height - SELECT_BOX_SIZE) / 2;
		graphics.fill(boxX, boxY, boxX + SELECT_BOX_SIZE, boxY + SELECT_BOX_SIZE,
			chosen ? 0xFF2E73D2 : 0x401A1F26);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, boxX, boxY, SELECT_BOX_SIZE, SELECT_BOX_SIZE,
			chosen ? 0xFF69B0FF : 0xFF65707C);
	}

	private void renderPlayerFace(GuiGraphics graphics, int x, int y) {
		Minecraft minecraft = Minecraft.getInstance();
		UUID fallbackUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
		try {
			PlayerInfo info = minecraft.getConnection() != null ? minecraft.getConnection().getPlayerInfo(username) : null;
			//? if >=1.20.2 {
			PlayerSkin skin = info != null ? info.getSkin() : DefaultPlayerSkin.get(fallbackUuid);
			//? if <26.1
			PlayerFaceRenderer.draw(graphics, skin, x, y, FACE_SIZE);
			//? if >=26.1 && fabric
			//PlayerFaceRenderer.draw(graphics, skin, x, y, FACE_SIZE, 0xFFFFFFFF);
			//? if >=26.1 && (neoforge || forge)
			//PlayerFaceRenderer26.draw(graphics, skin, x, y, FACE_SIZE, 0xFFFFFFFF);
			//?} else {
			/*net.minecraft.resources.Identifier skin = info != null
				? info.getSkinLocation()
				: minecraft.getSkinManager().getInsecureSkinLocation(new com.mojang.authlib.GameProfile(fallbackUuid, username));
			PlayerFaceRenderer.draw(graphics, skin, x, y, FACE_SIZE);
			*///?}
		} catch (Throwable ignored) {
			graphics.fill(x, y, x + FACE_SIZE, y + FACE_SIZE, 0xFF344556);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		boolean chosen = selected != null && selected.getAsBoolean();
		output.add(NarratedElementType.TITLE, Component.literal(username + (chosen ? ", selected" : ", not selected")));
	}
}
