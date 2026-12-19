package com.centerresizablemode;

import java.util.Arrays;
import javax.inject.Inject;
import net.runelite.api.BufferProvider;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetSizeMode;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.DrawManager;

@PluginDescriptor(
	name = "Center Resizable Mode",
	description = "Center the view between the left edge and the open side panel",
	tags = {"camera", "viewport", "inventory", "resizable"}
)
public class CenterResizableModePlugin extends Plugin
{
	@Inject
	Client client;

	@Inject
	ClientThread clientThread;

	@Inject
	DrawManager drawManager;

	private Widget adjusted;
	private int originalWidth;
	static int sceneWidth = -1;

	private final Runnable frameComplete = this::afterDraw;
	private int openDialog;
	private boolean refreshLayout;

	@Override
	protected void startUp()
	{
		drawManager.registerEveryFrameListener(frameComplete);
	}

	@Override
	protected void shutDown()
	{
		drawManager.unregisterEveryFrameListener(frameComplete);
		clientThread.invoke(() -> {
			openDialog = 0;
			refreshLayout = false;
			restore();
		});
	}

	private void afterDraw()
	{
		// Native packets can open interfaces before ClientTick. Release the
		// temporary picking width as soon as the GPU has finished this frame.
		restore();
		if (refreshLayout)
		{
			refreshLayout = false;
			// The first full-width draw updates the cached viewport dimensions.
			// Queue the same root layout pass used by a real canvas resize.
			client.invalidateStretching(true);
		}
	}

	@Subscribe(priority = 100)
	public void onBeforeRender(BeforeRender event)
	{
		int width = client.getCanvasWidth();
		int edge = width;
		Widget viewport = null;
		if (client.getGameState() == GameState.LOGGED_IN && client.isResized())
		{
			switch (client.getTopLevelInterfaceId())
			{
				case InterfaceID.TOPLEVEL_OSRS_STRETCH:
					viewport = client.getWidget(InterfaceID.ToplevelOsrsStretch.VIEWPORT);
					edge = panelEdge(client.getWidget(InterfaceID.ToplevelOsrsStretch.SIDE_MENU),
						client.getWidget(InterfaceID.ToplevelOsrsStretch.SIDE_CONTAINER), width);
					break;
				case InterfaceID.TOPLEVEL_PRE_EOC:
					viewport = client.getWidget(InterfaceID.ToplevelPreEoc.VIEWPORT);
					Widget panel = client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER);
					edge = panelEdge(panel, panel, width);
					break;
			}
		}

		int dialog = 0;
		if (viewport != null)
		{
			if (visible(InterfaceID.Worldmap.UNIVERSE) || visible(InterfaceID.Worldmap.WINDOW))
			{
				dialog = InterfaceID.WORLDMAP;
			}
			else if (visible(InterfaceID.Fairyrings.ROOT_RECT0) || visible(InterfaceID.Fairyrings.ROOT_MODEL1))
			{
				dialog = InterfaceID.FAIRYRINGS;
			}
		}

		if (dialog != openDialog)
		{
			openDialog = dialog;
			refreshLayout = dialog != 0 && client.getDrawCallbacks() instanceof SceneProjection;
		}
		if (viewport == null || viewport.isHidden() || edge == width || !client.isGpu()
			|| !(client.getDrawCallbacks() instanceof SceneProjection)
			|| viewport.getWidthMode() != WidgetSizeMode.MINUS || viewport.getRelativeX() != 0
			|| dialog != 0 || visible(InterfaceID.Settings.INFINITE)
			|| client.getComponentTable().get(InterfaceID.ToplevelOsrsStretch.MAINMODAL) != null
			|| client.getComponentTable().get(InterfaceID.ToplevelPreEoc.MAINMODAL) != null)
		{
			restore();
			return;
		}

		if (adjusted == viewport && originalWidth == width && sceneWidth == edge && viewport.getWidth() == edge)
		{
			clearOverlayStrip(edge, width);
			return;
		}
		restore();
		if (viewport.getWidth() == width)
		{
			adjusted = viewport;
			originalWidth = width;
			sceneWidth = edge;
			setSceneWidth(viewport, edge);
			clearOverlayStrip(edge, width);
		}
	}

	private void clearOverlayStrip(int edge, int canvasWidth)
	{
		// Native scene drawing clears only the picking viewport. Clear the rest
		// of the ARGB overlay buffer before this frame's widgets and overlays draw.
		BufferProvider buffer = client.getBufferProvider();
		if (buffer == null || buffer.getWidth() != canvasWidth)
		{
			return;
		}
		int[] pixels = buffer.getPixels();
		int height = buffer.getHeight();
		if (pixels == null || height > pixels.length / canvasWidth)
		{
			return;
		}
		for (int y = 0; y < height; y++)
		{
			int row = y * canvasWidth;
			Arrays.fill(pixels, row + edge, row + canvasWidth, 0);
		}
	}

	private int panelEdge(Widget frame, Widget content, int width)
	{
		if (frame == null || frame.isHidden() || content == null || content.isHidden()
			|| frame.getWidth() <= 0 || content.getHeight() <= 0)
		{
			return width;
		}
		int x = frame.getCanvasLocation().getX();
		return x > width / 2 && x < width ? x : width;
	}

	private boolean visible(int id)
	{
		Widget widget = client.getWidget(id);
		return widget != null && !widget.isHidden();
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		restore();
	}

	@SuppressWarnings("deprecation")
	private static void setSceneWidth(Widget viewport, int width)
	{
		// Temporary computed bounds only. Client scripts keep the native layout.
		viewport.setWidth(width);
	}

	private void restore()
	{
		if (adjusted != null && adjusted.getWidth() == sceneWidth)
		{
			setSceneWidth(adjusted, originalWidth);
		}
		adjusted = null;
		sceneWidth = -1;
	}
}


