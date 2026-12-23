package debugstick;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

public class ItemDebugStick extends Item
{
	public static final int ITEM_ID = 2268;
	public static final ItemDebugStick INSTANCE = new ItemDebugStick();

	public ItemDebugStick()
	{
		this.setMaxStackSize(1);
		this.setTranslationKey("debug_stick");
		this.setCreativeTab(CreativeTabs.TOOLS);
	}

	public static void register()
	{
		Item.REGISTRY.register(ITEM_ID, new ResourceLocation("minecraft", "debug_stick"), INSTANCE);
	}

	@Override
	public boolean hasEffect(ItemStack stack)
	{
		return true;
	}

	@Override
	public String getItemStackDisplayName(ItemStack stack)
	{
		return "Debug Stick";
	}
}
