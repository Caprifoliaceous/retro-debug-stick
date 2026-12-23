package debugstick.mixin;

import debugstick.DebugStickHandler;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerControllerMP.class)
public abstract class PlayerControllerMPMixin
{
	@Inject(method = "processRightClickBlock", at = @At("HEAD"), cancellable = true)
	private void debugstick$processRightClickBlock(EntityPlayerSP player, WorldClient worldIn, BlockPos pos, EnumFacing direction, Vec3d vec3d, EnumHand hand, CallbackInfoReturnable<EnumActionResult> cir)
	{
		ItemStack stack = player.getHeldItem(hand);
		if (DebugStickHandler.isDebugStick(stack))
		{
			DebugStickHandler.handleUse(player, stack, pos);
			cir.setReturnValue(EnumActionResult.SUCCESS);
		}
	}

	@Inject(method = "clickBlock", at = @At("HEAD"), cancellable = true)
	private void debugstick$clickBlock(BlockPos pos, EnumFacing facing, CallbackInfoReturnable<Boolean> cir)
	{
		EntityPlayerSP player = Minecraft.getMinecraft().player;
		if (player == null)
		{
			return;
		}
		ItemStack stack = player.getHeldItemMainhand();
		if (DebugStickHandler.isDebugStick(stack))
		{
			DebugStickHandler.handleAttack(player, stack, pos);
			cir.setReturnValue(Boolean.FALSE);
		}
	}

	@Inject(method = "onPlayerDamageBlock", at = @At("HEAD"), cancellable = true)
	private void debugstick$onPlayerDamageBlock(BlockPos pos, EnumFacing facing, CallbackInfoReturnable<Boolean> cir)
	{
		EntityPlayerSP player = Minecraft.getMinecraft().player;
		if (player != null && DebugStickHandler.isDebugStick(player.getHeldItemMainhand()))
		{
			cir.setReturnValue(Boolean.FALSE);
		}
	}
}
