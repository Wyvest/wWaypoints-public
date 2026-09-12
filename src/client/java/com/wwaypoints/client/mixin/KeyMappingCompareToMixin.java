package com.wwaypoints.client.mixin;

import com.wwaypoints.client.ModKeybindings;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.class)
public class KeyMappingCompareToMixin {
	private static final String CATEGORY_WWAYPOINTS = "wwaypoints:wwaypoints";
	private static final String CATEGORY_CREATE_WAYPOINT = "wwaypoints:create_waypoint";
	private static final String CATEGORY_EXTRAS = "wwaypoints:extras";
	private static final String TOGGLE_SNEAK = "key.wwaypoints.toggle_sneak";

	@Inject(method = "compareTo(Lnet/minecraft/client/KeyMapping;)I", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$sortSpecialModKeybinds(KeyMapping other, CallbackInfoReturnable<Integer> cir) {
		if (other == null) {
			return;
		}
		KeyMapping self = (KeyMapping) (Object) this;
		String selfName = self.getName();
		String otherName = other.getName();

		int selfCategoryOrder = wwaypoints$categoryOrder(self);
		int otherCategoryOrder = wwaypoints$categoryOrder(other);
		if (selfCategoryOrder >= 0 && otherCategoryOrder >= 0 && self.getCategory() != other.getCategory()) {
			cir.setReturnValue(Integer.compare(selfCategoryOrder, otherCategoryOrder));
			return;
		}

		int selfCreateOrder = ModKeybindings.createPresetKeyOrder(selfName);
		int otherCreateOrder = ModKeybindings.createPresetKeyOrder(otherName);
		if (selfCreateOrder >= 0 || otherCreateOrder >= 0) {
			if (selfCreateOrder >= 0 && otherCreateOrder >= 0) {
				cir.setReturnValue(Integer.compare(selfCreateOrder, otherCreateOrder));
			}
			return;
		}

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
		//? if >=1.21.9 {
		if (self.getCategory() != KeyMapping.Category.MOVEMENT || other.getCategory() != KeyMapping.Category.MOVEMENT) {
		//?} else {
		/*if (!"key.categories.movement".equals(self.getCategory()) || !"key.categories.movement".equals(other.getCategory())) {
		*///?}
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

	private static int wwaypoints$categoryOrder(KeyMapping mapping) {
		//? if >=1.21.9 {
		if (mapping == null || mapping.getCategory() == null || mapping.getCategory().id() == null) {
			return -1;
		}
		return switch (mapping.getCategory().id().toString()) {
			case CATEGORY_WWAYPOINTS -> 0;
			case CATEGORY_CREATE_WAYPOINT -> 1;
			case CATEGORY_EXTRAS -> 2;
			default -> -1;
		};
		//?} else {
		/*if (mapping == null || mapping.getCategory() == null) return -1;
		return switch (mapping.getCategory()) {
			case "key.categories.wwaypoints" -> 0;
			case "key.categories.wwaypoints.create_waypoint" -> 1;
			case "key.categories.wwaypoints.extras" -> 2;
			default -> -1;
		};
		*///?}
	}
}

