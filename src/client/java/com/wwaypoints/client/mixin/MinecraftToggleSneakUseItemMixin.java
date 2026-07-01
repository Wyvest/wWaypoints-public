package com.wwaypoints.client.mixin;

import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public class MinecraftToggleSneakUseItemMixin {
	@Shadow public MultiPlayerGameMode gameMode;
	@Shadow public LocalPlayer player;

	@WrapOperation(
		method = "startUseItem",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"
		)
	)
	private InteractionResult wwaypoints$toggleSneakImprove_useItemOn(
		MultiPlayerGameMode gameMode,
		LocalPlayer player,
		InteractionHand hand,
		BlockHitResult hit,
		Operation<InteractionResult> original
	) {
		if (!WaypointsClient.areToggleSneakImprovementsEnabled() || !WaypointsClient.isToggleSneakEnabled()) {
			return original.call(gameMode, player, hand, hit);
		}
		if (gameMode == null || player == null || hit == null) {
			return InteractionResult.PASS;
		}

		if (!wwaypoints$hitLooksInteractable(player, hit)) {
			return original.call(gameMode, player, hand, hit);
		}

		if (wwaypoints$itemWouldSucceedHere(player, hand, hit)) {
			InteractionResult attempt = original.call(gameMode, player, hand, hit);
			if (attempt != null && attempt.consumesAction()) {
				return attempt;
			}
			// If we predicted "success" but vanilla did nothing (e.g., placement blocked by collision/too-close),
			// fall through to the block interaction reroute.
		}

		InteractionResult rerouted = wwaypoints$useItemOnAsIfNotSneaking(gameMode, player, hand, hit, original);
		if (rerouted instanceof InteractionResult.Success success && success.swingSource() != InteractionResult.SwingSource.CLIENT) {
			return new InteractionResult.Success(InteractionResult.SwingSource.CLIENT, success.itemContext());
		}
		if (rerouted == InteractionResult.PASS) {
			if (hand == InteractionHand.MAIN_HAND) {
				player.swing(hand);
			}
			return InteractionResult.FAIL;
		}
		// Prefer not to hard-block other hand processing / vanilla fallback when our reroute fails.
		if (rerouted instanceof InteractionResult.Fail) {
			return InteractionResult.PASS;
		}
		return rerouted;
	}

	@Unique
	private boolean wwaypoints$hitLooksInteractable(LocalPlayer player, BlockHitResult hit) {
		Level level = player.level();
		if (level == null) {
			return false;
		}
		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		if (state == null) {
			return false;
		}
		if (state.getMenuProvider(level, pos) != null) {
			return true;
		}
		Block block = state.getBlock();
		return block instanceof DoorBlock
			|| block instanceof TrapDoorBlock
			|| block instanceof FenceGateBlock
			|| block instanceof ButtonBlock
			|| block instanceof LeverBlock
			|| block instanceof NoteBlock
			|| block instanceof RepeaterBlock
			|| block instanceof ComparatorBlock
			|| block instanceof EnderChestBlock;
	}

	@Unique
	private boolean wwaypoints$itemWouldSucceedHere(LocalPlayer player, InteractionHand hand, BlockHitResult hit) {
		ItemStack stack = player.getItemInHand(hand);
		if (stack == null || stack.isEmpty()) {
			return false;
		}

		if (stack.has(DataComponents.FOOD)) {
			FoodProperties food = stack.get(DataComponents.FOOD);
			boolean canAlwaysEat = food != null && food.canAlwaysEat();
			return player.canEat(canAlwaysEat);
		}

		if (stack.getItem() instanceof BlockItem blockItem) {
			BlockPlaceContext ctx = new BlockPlaceContext(player, hand, stack, hit);
			ctx = blockItem.updatePlacementContext(ctx);
			if (ctx == null) {
				return false;
			}
			BlockItemInvoker invoker = (BlockItemInvoker) (Object) blockItem;
			BlockState placementState = invoker.wwaypoints$getPlacementState(ctx);
			return placementState != null && invoker.wwaypoints$canPlace(ctx, placementState);
		}

		if (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)) {
			return false;
		}
		if (stack.is(Items.TOTEM_OF_UNDYING)) {
			return false;
		}

		// Unknown items may have meaningful right click actions (e.g., pearls/buckets). Preserve vanilla behavior.
		return true;
	}

	@Unique
	private InteractionResult wwaypoints$ensureClientSwingResult(LocalPlayer player, InteractionHand hand, InteractionResult result) {
		if (result instanceof InteractionResult.Success success) {
			if (success.swingSource() == InteractionResult.SwingSource.CLIENT) {
				return result;
			}
			return new InteractionResult.Success(InteractionResult.SwingSource.CLIENT, success.itemContext());
		}
		if (result != null && result.consumesAction() && player != null) {
			player.swing(hand);
		}
		return result;
	}

	@Unique
	private InteractionResult wwaypoints$useItemOnAsIfNotSneaking(
		MultiPlayerGameMode gameMode,
		LocalPlayer player,
		InteractionHand hand,
		BlockHitResult hit,
		Operation<InteractionResult> original
	) {
		if (player == null || player.connection == null || player.input == null || player.input.keyPresses == null) {
			return InteractionResult.PASS;
		}

		Input originalInput = player.input.keyPresses;
		boolean shouldSendInputPackets = originalInput.shift();
		Input noShift = shouldSendInputPackets ? new Input(
			originalInput.forward(),
			originalInput.backward(),
			originalInput.left(),
			originalInput.right(),
			originalInput.jump(),
			false,
			originalInput.sprint()
		) : originalInput;

		try {
			if (shouldSendInputPackets) {
				player.connection.send(new ServerboundPlayerInputPacket(noShift));
			}
			WaypointsClient.pushToggleSneakInteractionSuppression();
			try {
				return original.call(gameMode, player, hand, hit);
			} finally {
				WaypointsClient.popToggleSneakInteractionSuppression();
			}
		} finally {
			if (shouldSendInputPackets) {
				player.connection.send(new ServerboundPlayerInputPacket(originalInput));
			}
		}
	}
}
