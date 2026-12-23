package debugstick.mixin;

import debugstick.ItemDebugStick;

import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderItem.class)
public abstract class RenderItemMixin
{
	@Inject(method = "registerItems", at = @At("RETURN"))
	private void debugstick$registerItems(CallbackInfo ci)
	{
		((RenderItem)(Object)this).getItemModelMesher().register(ItemDebugStick.INSTANCE, 0, new ModelResourceLocation("stick", "inventory"));
	}
}
