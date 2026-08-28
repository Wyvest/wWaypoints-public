package com.wwaypoints.client.screen;

import com.wwaypoints.client.mixin.EditBoxAccessor;
import net.minecraft.client.gui.components.EditBox;

final class CompatEditBox {
	private CompatEditBox() {
	}

	static boolean isBordered(EditBox editBox) {
		if (editBox == null) return false;
		//? if >=1.20.2 {
		return editBox.isBordered();
		//?} else {
		/*return ((EditBoxAccessor) editBox).wwaypoints$isBordered();
		*///?}
	}
}
