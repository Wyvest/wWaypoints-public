package com.wwaypoints.legacy.mixin;

import com.wwaypoints.WaypointsClient;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.BeaconBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BrewingStandBlock;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.CommandBlock;
import net.minecraft.block.ComparatorBlock;
import net.minecraft.block.CraftingTableBlock;
import net.minecraft.block.DispenserBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.EnchantingTableBlock;
import net.minecraft.block.EnderChestBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.FurnaceBlock;
import net.minecraft.block.HopperBlock;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.NoteBlock;
import net.minecraft.block.RepeaterBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.client.ClientPlayerInteractionManager;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.AxeItem;
import net.minecraft.item.BlockItem;
import net.minecraft.item.FoodItem;
import net.minecraft.item.GoldenAppleItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.ShovelItem;
import net.minecraft.item.SwordItem;
import net.minecraft.network.packet.c2s.play.PlayerMovementActionC2SPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 1.8.9 counterpart of MinecraftToggleSneakUseItemMixin and PlayerToggleSneakSecondaryUseMixin ("better sneak
 * interactions"): while toggle sneak is on, right-clicking a door, lever, container and the like with nothing in hand
 * that would be used there acts as if not sneaking, so it opens or flips instead of doing nothing. The server is told
 * the player stopped sneaking for that one click; held items that place or get eaten keep vanilla's sneaking use.
 */
@Mixin(net.minecraft.client.Minecraft.class)
public abstract class ToggleSneakUseBlockMixin {
	@Redirect(method = "doUse", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/ClientPlayerInteractionManager;useBlock(Lnet/minecraft/client/entity/living/player/LocalClientPlayerEntity;Lnet/minecraft/client/world/ClientWorld;Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;Lnet/minecraft/util/math/Vec3d;)Z"))
	private boolean wwaypoints$useBlockAsIfNotSneaking(ClientPlayerInteractionManager manager, LocalClientPlayerEntity player,
		ClientWorld world, ItemStack stack, BlockPos pos, Direction side, Vec3d hit) {
		if (!WaypointsClient.areBetterSneakInteractionsEnabled() || !WaypointsClient.isToggleSneakEnabled()
			|| WaypointsClient.isToggleSneakVanillaSneakInteractionOverrideActive()
			|| player == null || world == null || pos == null || !player.isSneaking()
			|| !interactable(world.getBlockState(pos).getBlock()) || itemWouldBeUsed(player, world, stack, pos, side)) {
			return manager.useBlock(player, world, stack, pos, side, hit);
		}
		player.networkHandler.sendPacket(new PlayerMovementActionC2SPacket(player, PlayerMovementActionC2SPacket.Action.STOP_SNEAKING));
		boolean inputSneaking = player.input.sneaking;
		player.input.sneaking = false;
		WaypointsClient.pushToggleSneakInteractionSuppression();
		try {
			return manager.useBlock(player, world, stack, pos, side, hit);
		} finally {
			WaypointsClient.popToggleSneakInteractionSuppression();
			player.input.sneaking = inputSneaking;
			player.networkHandler.sendPacket(new PlayerMovementActionC2SPacket(player, PlayerMovementActionC2SPacket.Action.START_SNEAKING));
		}
	}

	private static boolean interactable(Block block) {
		return block instanceof ChestBlock || block instanceof EnderChestBlock || block instanceof FurnaceBlock
			|| block instanceof DispenserBlock || block instanceof HopperBlock || block instanceof BrewingStandBlock
			|| block instanceof EnchantingTableBlock || block instanceof AnvilBlock || block instanceof CraftingTableBlock
			|| block instanceof BeaconBlock || block instanceof CommandBlock || block instanceof DoorBlock
			|| block instanceof TrapdoorBlock || block instanceof FenceGateBlock || block instanceof ButtonBlock
			|| block instanceof LeverBlock || block instanceof NoteBlock || block instanceof RepeaterBlock
			|| block instanceof ComparatorBlock;
	}

	/** Whether sneak-using the held item here would do something, in which case vanilla's sneaking use stays. */
	private static boolean itemWouldBeUsed(LocalClientPlayerEntity player, ClientWorld world, ItemStack stack, BlockPos pos, Direction side) {
		if (stack == null) return false;
		var item = stack.getItem();
		if (item instanceof FoodItem) return item instanceof GoldenAppleItem || player.canEat(false);
		if (item instanceof BlockItem block) return block.onPlace(world, pos, side, player, stack);
		return !(item instanceof SwordItem || item instanceof AxeItem || item instanceof PickaxeItem || item instanceof ShovelItem
			|| item instanceof HoeItem);
	}
}
