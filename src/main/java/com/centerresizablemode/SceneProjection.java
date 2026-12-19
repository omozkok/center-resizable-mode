package com.centerresizablemode;

import net.runelite.api.Client;

/** Marker for the launcher renderer that draws beyond the native picking area. */
public interface SceneProjection
{
	static int overhang(Client client)
	{
		int width = client.getViewportWidth();
		if (width != CenterResizableModePlugin.sceneWidth || client.getViewportXOffset() != 0)
		{
			return 0;
		}
		return Math.max(0, client.getCanvasWidth() - width);
	}
}
