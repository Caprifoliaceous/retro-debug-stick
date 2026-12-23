package debugstick;

import java.util.Collection;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;

public final class DebugStickHandler
{
	private static final String TAG_NAME = "DebugProperty";

	private DebugStickHandler()
	{
	}

	public static boolean isDebugStick(ItemStack stack)
	{
		if (stack.isEmpty())
		{
			return false;
		}
		if (stack.getItem() == ItemDebugStick.INSTANCE)
		{
			return true;
		}
		if (stack.getItem() == Items.STICK)
		{
			NBTTagCompound tag = stack.getTagCompound();
			return tag != null && tag.getBoolean("DebugStick");
		}
		return false;
	}

	public static void handleUse(EntityPlayerSP player, ItemStack stack, BlockPos pos)
	{
		if (!canUse(player))
		{
			return;
		}
		IBlockState state = player.world.getBlockState(pos);
		BlockStateContainer container = state.getBlock().getBlockState();
		Collection<IProperty<?>> properties = container.getProperties();
		String blockId = getBlockId(state);
		if (properties.isEmpty())
		{
			message(player, blockId + " has no properties");
			return;
		}
		NBTTagCompound tag = stack.getOrCreateSubCompound(TAG_NAME);
		IProperty<?> property = container.getProperty(tag.getString(blockId));
		if (property == null)
		{
			property = properties.iterator().next();
		}
		IBlockState newState = cycleState(state, property, player.isSneaking());
		applyStateChange(player, pos, newState);
		message(player, property.getName() + " to " + getValueName(newState, property));
	}

	public static void handleAttack(EntityPlayerSP player, ItemStack stack, BlockPos pos)
	{
		if (!canUse(player))
		{
			return;
		}
		IBlockState state = player.world.getBlockState(pos);
		BlockStateContainer container = state.getBlock().getBlockState();
		Collection<IProperty<?>> properties = container.getProperties();
		String blockId = getBlockId(state);
		if (properties.isEmpty())
		{
			message(player, blockId + " has no properties");
			return;
		}
		NBTTagCompound tag = stack.getOrCreateSubCompound(TAG_NAME);
		IProperty<?> property = container.getProperty(tag.getString(blockId));
		property = getRelative(properties, property, player.isSneaking());
		String name = property.getName();
		tag.setString(blockId, name);
		syncHeldStack(player, stack);
		message(player, "selected " + name + " (" + getValueName(state, property) + ")");
	}

	private static boolean canUse(EntityPlayerSP player)
	{
		return player.isCreative() && player.canUseCommand(2, "");
	}

	private static String getBlockId(IBlockState state)
	{
		ResourceLocation name = Block.REGISTRY.getNameForObject(state.getBlock());
		return String.valueOf(name);
	}

	private static <T extends Comparable<T>> IBlockState cycleState(IBlockState state, IProperty<T> property, boolean backwards)
	{
		return state.withProperty(property, getRelative(property.getAllowedValues(), state.getValue(property), backwards));
	}

	private static <T> T getRelative(Iterable<T> values, T current, boolean backwards)
	{
		return backwards ? getPrevious(values, current) : getNext(values, current);
	}

	private static <T> T getNext(Iterable<T> values, T current)
	{
		Iterator<T> iterator = values.iterator();
		T first = iterator.next();
		if (current != null)
		{
			T next = first;
			while (next != current)
			{
				if (iterator.hasNext())
				{
					next = iterator.next();
				}
				else
				{
					return first;
				}
			}
			if (iterator.hasNext())
			{
				return iterator.next();
			}
		}
		return first;
	}

	private static <T> T getPrevious(Iterable<T> values, T current)
	{
		Iterator<T> iterator = values.iterator();
		T previous = null;
		while (iterator.hasNext())
		{
			T next = iterator.next();
			if (next == current)
			{
				if (previous == null)
				{
					previous = iterator.hasNext() ? getLast(iterator) : current;
				}
				break;
			}
			previous = next;
		}
		return previous;
	}

	private static <T> T getLast(Iterator<T> iterator)
	{
		T last = null;
		while (iterator.hasNext())
		{
			last = iterator.next();
		}
		return last;
	}

	private static <T extends Comparable<T>> String getValueName(IBlockState state, IProperty<T> property)
	{
		return property.getName(state.getValue(property));
	}

	@SuppressWarnings("unchecked")
	private static <T extends Comparable<T>> String getValueName(IProperty<T> property, Comparable<?> value)
	{
		return property.getName((T)value);
	}

	private static void applyStateChange(EntityPlayerSP player, BlockPos pos, IBlockState newState)
	{
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.isSingleplayer() && mc.getIntegratedServer() != null)
		{
			final MinecraftServer server = mc.getIntegratedServer();
			final int dimension = player.dimension;
			server.addScheduledTask(() -> {
				WorldServer world = server.getWorld(dimension);
				if (world != null)
				{
					world.setBlockState(pos, newState, 18);
				}
			});
		}
		else
		{
			player.sendChatMessage("/setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + formatBlockState(newState));
		}
	}

	private static String formatBlockState(IBlockState state)
	{
		StringBuilder builder = new StringBuilder();
		builder.append(getBlockId(state));
		boolean first = true;
		for (Map.Entry<IProperty<?>, Comparable<?>> entry : state.getProperties().entrySet())
		{
			builder.append(first ? ' ' : ',');
			first = false;
			builder.append(entry.getKey().getName()).append('=').append(getValueName(entry.getKey(), entry.getValue()));
		}
		return builder.toString();
	}

	private static void syncHeldStack(EntityPlayerSP player, ItemStack stack)
	{
		Minecraft.getMinecraft().playerController.sendSlotPacket(stack, 36 + player.inventory.currentItem);
	}

	private static void message(EntityPlayerSP player, String text)
	{
		player.sendStatusMessage(new TextComponentString(text), true);
	}
}
