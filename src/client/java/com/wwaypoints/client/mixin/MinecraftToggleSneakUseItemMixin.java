package com.wwaypoints.client.mixin;

import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
//? if >=1.20.5
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.BlockPos;
//? if >=1.21.2
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
//? if !(forge && <1.21.11) {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//?} else
//import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Supplier;

@Mixin(Minecraft.class)
public class MinecraftToggleSneakUseItemMixin {
	@Shadow public MultiPlayerGameMode gameMode;
	@Shadow public LocalPlayer player;
	@Shadow public HitResult hitResult;

	// Forge 47/52 do not ship MixinExtras. Preserve the same operation wrapper
	// through a standard redirect on only those two supported Forge targets.
	//? if forge && <1.21.11
	//@Redirect(
	//? if !(forge && <1.21.11)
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
		BlockHitResult hit
		//? if !(forge && <1.21.11)
		, Operation<InteractionResult> original
	) {
		//? if forge && <1.21.11
		//Supplier<InteractionResult> originalCall = () -> gameMode.useItemOn(player, hand, hit);
		//? if !(forge && <1.21.11)
		Supplier<InteractionResult> originalCall = () -> original.call(gameMode, player, hand, hit);
		if (!WaypointsClient.areBetterSneakInteractionsEnabled() || !WaypointsClient.isToggleSneakEnabled()) {
			return originalCall.get();
		}
		if (WaypointsClient.isToggleSneakVanillaSneakInteractionOverrideActive()) {
			return originalCall.get();
		}
		if (gameMode == null || player == null || hit == null) {
			// Still delegate: this operation is a wrapper chain, and other mods' interaction
			// handling lives inside it. Returning a synthesized result here would cancel them.
			return originalCall.get();
		}

		if (wwaypoints$shouldWaterlogSlabWithBucket(player, hand)) {
			return wwaypoints$withToggleSneakShiftSuppressed(player, originalCall);
		}

		if (!wwaypoints$hitLooksInteractable(player, hit)) {
			return originalCall.get();
		}

		// Commit to the placement prediction and make exactly one call. Other mods wrap this same
		// operation -- Tweakeroo's flexible block placement and hand restock both run inside it --
		// so invoking it twice would drive their placement pipeline twice for a single click. The
		// prediction uses the same getPlacementState/canPlace pair vanilla itself uses.
		if (wwaypoints$itemWouldSucceedHere(player, hand, hit)) {
			return originalCall.get();
		}

		InteractionResult rerouted = wwaypoints$useItemOnAsIfNotSneaking(player, originalCall);
		//? if >=1.21.2 {
		if (rerouted instanceof InteractionResult.Success success && success.swingSource() != InteractionResult.SwingSource.CLIENT) {
			return new InteractionResult.Success(InteractionResult.SwingSource.CLIENT, success.itemContext());
		}
		//?}
		if (rerouted == InteractionResult.PASS) {
			if (hand == InteractionHand.MAIN_HAND) {
				//? if >=26.3 {
				/*player.swing(hand, player.getItemInHand(hand).getInteractAnimation(), false);
				*///?} else {
				player.swing(hand);
				//?}
			}
			return InteractionResult.FAIL;
		}
		// Prefer not to hard-block other hand processing / vanilla fallback when our reroute fails.
		//? if >=1.21.2
		if (rerouted instanceof InteractionResult.Fail) {
		//? if <1.21.2
		//if (rerouted == InteractionResult.FAIL) {
			return InteractionResult.PASS;
		}
		return rerouted;
	}

	//? if forge && <1.21.11
	//@Redirect(
	//? if !(forge && <1.21.11)
	@WrapOperation(
		method = "startUseItem",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"
		)
	)
	private InteractionResult wwaypoints$toggleSneakImprove_useItem(
		MultiPlayerGameMode gameMode,
		Player player,
		InteractionHand hand
		//? if !(forge && <1.21.11)
		, Operation<InteractionResult> original
	) {
		//? if forge && <1.21.11
		//Supplier<InteractionResult> originalCall = () -> gameMode.useItem(player, hand);
		//? if !(forge && <1.21.11)
		Supplier<InteractionResult> originalCall = () -> original.call(gameMode, player, hand);
		if (!WaypointsClient.areBetterSneakInteractionsEnabled() || !WaypointsClient.isToggleSneakEnabled()) {
			return originalCall.get();
		}
		if (WaypointsClient.isToggleSneakVanillaSneakInteractionOverrideActive()) {
			return originalCall.get();
		}
		if (!(player instanceof LocalPlayer localPlayer) || !wwaypoints$shouldWaterlogSlabWithBucket(player, hand)) {
			return originalCall.get();
		}
		return wwaypoints$withToggleSneakShiftSuppressed(localPlayer, originalCall);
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

		//? if >=1.20.5 {
		if (stack.has(DataComponents.FOOD)) {
			FoodProperties food = stack.get(DataComponents.FOOD);
		//?} else {
		/*if (stack.isEdible()) {
			FoodProperties food = stack.getItem().getFoodProperties();
		*///?}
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
	private boolean wwaypoints$shouldWaterlogSlabWithBucket(Player player, InteractionHand hand) {
		if (player == null || hand == null || !(hitResult instanceof BlockHitResult blockHit)) {
			return false;
		}
		ItemStack stack = player.getItemInHand(hand);
		if (stack == null || !stack.is(Items.WATER_BUCKET)) {
			return false;
		}
		Level level = player.level();
		if (level == null) {
			return false;
		}
		BlockPos pos = blockHit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		if (state == null || !(state.getBlock() instanceof SlabBlock)) {
			return false;
		}
		if (state.getValue(SlabBlock.WATERLOGGED)) {
			return false;
		}
		return state.getBlock() instanceof LiquidBlockContainer container
			//? if >=26.4 {
			/*&& container.canPlaceLiquid(player, level, pos, state, Fluids.WATER.defaultFluidState());
			*///?} else if >=1.20.2 {
			&& container.canPlaceLiquid(player, level, pos, state, Fluids.WATER);
			//?}
			//? if <1.20.2
			//&& container.canPlaceLiquid(level, pos, state, Fluids.WATER);
	}

	@Unique
	private InteractionResult wwaypoints$ensureClientSwingResult(LocalPlayer player, InteractionHand hand, InteractionResult result) {
		//? if >=1.21.2 {
		if (result instanceof InteractionResult.Success success) {
			if (success.swingSource() == InteractionResult.SwingSource.CLIENT) {
				return result;
			}
			return new InteractionResult.Success(InteractionResult.SwingSource.CLIENT, success.itemContext());
		}
		//?}
		if (result != null && result.consumesAction() && player != null) {
			//? if >=26.3 {
			/*player.swing(hand, player.getItemInHand(hand).getInteractAnimation(), false);
			*///?} else {
			player.swing(hand);
			//?}
		}
		return result;
	}

	@Unique
	private InteractionResult wwaypoints$useItemOnAsIfNotSneaking(
		LocalPlayer player,
		Supplier<InteractionResult> originalCall
	) {
		return wwaypoints$withToggleSneakShiftSuppressed(player, originalCall);
	}

	@Unique
	private InteractionResult wwaypoints$withToggleSneakShiftSuppressed(LocalPlayer player, Supplier<InteractionResult> action) {
		//? if >=1.21.2 {
		if (player == null || player.connection == null || player.input == null || player.input.keyPresses == null) {
			return InteractionResult.PASS;
		}

		Input originalInput = player.input.keyPresses;
		Input noShift = wwaypoints$inputWithShift(originalInput, false);
		Input restored = originalInput.shift() ? originalInput : wwaypoints$inputWithShift(originalInput, true);

		try {
			player.input.keyPresses = noShift;
			player.connection.send(new ServerboundPlayerInputPacket(noShift));
			WaypointsClient.pushToggleSneakInteractionSuppression();
			try {
				return action.get();
			} finally {
				WaypointsClient.popToggleSneakInteractionSuppression();
			}
		} finally {
			player.input.keyPresses = originalInput;
			player.connection.send(new ServerboundPlayerInputPacket(restored));
		}
		//?} else {
		/*if (player == null || player.connection == null || player.input == null) {
			return InteractionResult.PASS;
		}
		boolean originalShift = player.input.shiftKeyDown;
		try {
			player.input.shiftKeyDown = false;
			player.connection.send(new ServerboundPlayerInputPacket(
				player.input.leftImpulse, player.input.forwardImpulse, player.input.jumping, false
			));
			WaypointsClient.pushToggleSneakInteractionSuppression();
			try {
				return action.get();
			} finally {
				WaypointsClient.popToggleSneakInteractionSuppression();
			}
		} finally {
			player.input.shiftKeyDown = originalShift;
			player.connection.send(new ServerboundPlayerInputPacket(
				player.input.leftImpulse, player.input.forwardImpulse, player.input.jumping, originalShift
			));
		}
		*///?}
	}

	//? if >=1.21.2 {
	@Unique
	private Input wwaypoints$inputWithShift(Input input, boolean shift) {
		return new Input(
			input.forward(),
			input.backward(),
			input.left(),
			input.right(),
			input.jump(),
			shift,
			input.sprint()
		);
	}
	//?}
}
