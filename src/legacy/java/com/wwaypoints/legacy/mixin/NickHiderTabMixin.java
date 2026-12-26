package com.wwaypoints.legacy.mixin;

import com.wwaypoints.client.NickHider;
import net.minecraft.client.gui.overlay.PlayerTabOverlay;
import net.minecraft.client.network.PlayerInfo;
import net.minecraft.scoreboard.team.Team;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 1.8.9 counterpart of NickHiderTabNameMixin: your own tab entry shows your account name with the team's format. */
@Mixin(PlayerTabOverlay.class)
public abstract class NickHiderTabMixin {
	@Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
	private void wwaypoints$accountTabName(PlayerInfo info, CallbackInfoReturnable<String> cir) {
		if (info == null || info.getProfile() == null || !NickHider.isLocal(info.getProfile().getId())) return;
		String real = NickHider.name().getString();
		String original = cir.getReturnValue();
		if (original == null || !net.minecraft.text.Formatting.strip(original).contains(real)) {
			cir.setReturnValue(Team.getMemberDisplayName(info.getTeam(), real));
		}
	}
}
