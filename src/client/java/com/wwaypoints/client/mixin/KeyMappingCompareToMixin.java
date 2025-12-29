package com.wwaypoints.client.mixin;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.class)
public class KeyMappingCompareToMixin {
	private static final String TOGGLE_SNEAK = "key.wwaypoints.toggle_sneak";

	@Inject(method = "compareTo(Lnet/minecraft/client/KeyMapping;)I", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$sortToggleSneakRightAfterSneak(KeyMapping other, CallbackInfoReturnable<Integer> cir) {
		if (other == null) {
			return;
		}
		KeyMapping self = (KeyMapping) (Object) this;
		String selfName = self.getName();
		String otherName = other.getName();
		boolean selfIsToggle = TOGGLE_SNEAK.equals(selfName);
		boolean otherIsToggle = TOGGLE_SNEAK.equals(otherName);
		if (!selfIsToggle && !otherIsToggle) {
			return;
		}

		if (selfIsToggle && otherIsToggle) {
			cir.setReturnValue(0);
			return;
		}

		// Only re-order within the movement category so we don't perturb other groups.
		if (self.getCategory() != KeyMapping.Category.MOVEMENT || other.getCategory() != KeyMapping.Category.MOVEMENT) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		KeyMapping sneak = mc != null && mc.options != null ? mc.options.keyShift : null;
		if (sneak == null) {
			return;
		}

		if (selfIsToggle) {
			if ("key.sneak".equals(otherName)) {
				cir.setReturnValue(1);
				return;
			}
			int sneakVsOther = sneak.compareTo(other);
			if (sneakVsOther < 0) {
				cir.setReturnValue(-1);
			} else if (sneakVsOther > 0) {
				cir.setReturnValue(1);
			} else {
				cir.setReturnValue(1);
			}
			return;
		}

		// other is toggle, self is not
		if ("key.sneak".equals(selfName)) {
			cir.setReturnValue(-1);
			return;
		}
		int sneakVsSelf = sneak.compareTo(self);
		if (sneakVsSelf < 0) {
			cir.setReturnValue(1);
		} else if (sneakVsSelf > 0) {
			cir.setReturnValue(-1);
		} else {
			cir.setReturnValue(-1);
		}
	}
}

