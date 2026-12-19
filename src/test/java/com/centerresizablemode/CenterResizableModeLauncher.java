package com.centerresizablemode;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class CenterResizableModeLauncher
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(CenterResizableModePlugin.class);
		RuneLite.main(args);
	}
}
