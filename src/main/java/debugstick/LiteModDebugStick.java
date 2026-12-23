package debugstick;

import com.mumfrey.liteloader.LiteMod;
import java.io.File;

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
		return "1.0.0";
	}

	@Override
	public void init(File configPath)
	{
		ItemDebugStick.register();
	}

	@Override
	public void upgradeSettings(String version, File configPath, File oldConfigPath)
	{
	}
}
