//? if >=1.21.2 {
package com.wwaypoints.client.mixin;

import net.minecraft.client.player.ClientInput;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientInput.class)
public interface ClientInputAccessor {
	@Accessor("keyPresses")
	Input wwaypoints$getKeyPresses();

	@Accessor("keyPresses")
	void wwaypoints$setKeyPresses(Input input);
}
//?}
