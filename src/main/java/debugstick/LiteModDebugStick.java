package debugstick;

import com.mumfrey.liteloader.LiteMod;
import java.io.File;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;

public class LiteModDebugStick implements LiteMod
{
	@Override
	public String getName()
	{
		return "debugstick";
	}

	@Override
	public String getVersion()
	{
		return "1.0.1";
	}

	@Override
	public void init(File configPath)
	{
		ItemDebugStick.register();
		Minecraft.getMinecraft().getRenderItem().getItemModelMesher().register(
			ItemDebugStick.INSTANCE, 0, new ModelResourceLocation("debug_stick", "inventory"));
	}

	@Override
	public void upgradeSettings(String version, File configPath, File oldConfigPath)
	{
	}
}
