package com.wwaypoints.client.mixin;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(BlockItem.class)
public interface BlockItemInvoker {
	@Invoker("getPlacementState")
	BlockState wwaypoints$getPlacementState(BlockPlaceContext context);

	@Invoker("canPlace")
	boolean wwaypoints$canPlace(BlockPlaceContext context, BlockState state);
}
