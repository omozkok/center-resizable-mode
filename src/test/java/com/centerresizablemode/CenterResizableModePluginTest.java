package com.centerresizablemode;

import java.util.Arrays;
import net.runelite.api.BufferProvider;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Point;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetSizeMode;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.ui.DrawManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@SuppressWarnings({"deprecation", "unchecked"})
public class CenterResizableModePluginTest
{
	private final CenterResizableModePlugin plugin = new CenterResizableModePlugin();
	private final Client client = mock(Client.class);
	private final Widget panel = mock(Widget.class);
	private final Widget view = mock(Widget.class);
	private int width = 765;
	private int renderWidth = width;
	private int x;

	@Before
	public void setup()
	{
		plugin.client = client;
		plugin.drawManager = new DrawManager();
		plugin.startUp();
		when(client.isGpu()).thenReturn(true);
		when(client.getDrawCallbacks()).thenReturn(new net.runelite.client.plugins.gpu.GpuPlugin());
		when(client.getViewportWidth()).thenAnswer(call -> renderWidth);
		when(client.getComponentTable()).thenReturn(mock(net.runelite.api.HashTable.class));
		plugin.clientThread = mock(ClientThread.class);
		doAnswer(call -> {
			call.getArgument(0, Runnable.class).run();
			return null;
		}).when(plugin.clientThread).invoke(any(Runnable.class));
		when(client.isResized()).thenReturn(true);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getCanvasWidth()).thenAnswer(call -> width);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_PRE_EOC);
		when(client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER)).thenReturn(panel);
		when(client.getWidget(InterfaceID.ToplevelPreEoc.VIEWPORT)).thenReturn(view);
		when(view.getId()).thenReturn(InterfaceID.ToplevelPreEoc.VIEWPORT);
		when(view.getWidthMode()).thenReturn(WidgetSizeMode.MINUS);
		when(view.getRelativeX()).thenAnswer(call -> x);
		when(view.getWidth()).thenAnswer(call -> renderWidth);
		doAnswer(call -> {
			x = call.getArgument(0);
			return null;
		}).when(view).setRelativeX(anyInt());
		doAnswer(call -> {
			renderWidth = call.getArgument(0);
			return null;
		}).when(view).setWidth(anyInt());
		when(panel.getWidth()).thenReturn(204);
		when(panel.getHeight()).thenReturn(275);
		when(panel.getCanvasLocation()).thenAnswer(call -> new Point(width - panel.getWidth(), 100));
	}

	private void render()
	{
		plugin.onBeforeRender(new BeforeRender());
	}

	@Test
	public void clearsLastFramesOverlaysOnlyBeyondPickingEdge()
	{
		BufferProvider buffer = mock(BufferProvider.class);
		int[] pixels = new int[width * 503 + 1];
		int mark = 0xffff00ff;
		Arrays.fill(pixels, mark);
		when(client.getBufferProvider()).thenReturn(buffer);
		when(buffer.getWidth()).thenReturn(width);
		when(buffer.getHeight()).thenReturn(503);
		when(buffer.getPixels()).thenReturn(pixels);
		render();
		for (int y = 0; y < 503; y++)
		{
			assertEquals(mark, pixels[y * width + 560]);
			assertEquals(0, pixels[y * width + 561]);
			assertEquals(0, pixels[y * width + 764]);
		}
		assertEquals(mark, pixels[width * 503]);
		int minimap = 20 * width + 600;
		pixels[minimap] = mark;
		finishFrame();
		assertEquals(mark, pixels[minimap]);
		render();
		assertEquals(0, pixels[minimap]);
		finishFrame();
		pixels[minimap] = mark;
		when(panel.isHidden()).thenReturn(true);
		render();
		assertEquals(mark, pixels[minimap]);
	}

	@Test
	public void skipsBufferWhileCanvasIsBeingResized()
	{
		BufferProvider buffer = mock(BufferProvider.class);
		when(client.getBufferProvider()).thenReturn(buffer);
		when(buffer.getWidth()).thenReturn(width - 1);
		render();
		verify(buffer, never()).getPixels();
		when(buffer.getWidth()).thenReturn(width);
		when(buffer.getHeight()).thenReturn(503);
		when(buffer.getPixels()).thenReturn(new int[width]);
		render();
		assertScene(204);
	}

	@Test
	public void modernResizesWithoutDriftAndRestoresOnClose()
	{
		render();
		assertScene(204);
		render();
		assertScene(204);
		plugin.onClientTick(null);
		assertScene(0);
		renderWidth = 1280;
		width = 1280;
		render();
		assertScene(204);
		verify(view, never()).revalidate();
		verify(view, never()).setOriginalWidth(anyInt());
		verify(view, never()).setOriginalX(anyInt());
		when(panel.isHidden()).thenReturn(true);
		render();
		assertScene(0);
	}

	@Test
	public void classicUsesOuterFrameAndRestoresOnDisable()
	{

		Widget frame = mock(Widget.class);
		when(frame.getWidth()).thenReturn(241);
		when(frame.getCanvasLocation()).thenReturn(new Point(524, 168));
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);
		when(client.getWidget(InterfaceID.ToplevelOsrsStretch.SIDE_MENU)).thenReturn(frame);
		when(client.getWidget(InterfaceID.ToplevelOsrsStretch.SIDE_CONTAINER)).thenReturn(panel);
		when(client.getWidget(InterfaceID.ToplevelOsrsStretch.VIEWPORT)).thenReturn(view);
		when(view.getId()).thenReturn(InterfaceID.ToplevelOsrsStretch.VIEWPORT);
		render();
		assertScene(241);
		plugin.shutDown();
		assertScene(0);
	}

	@Test
	public void fixedModeAndLogoutRestore()
	{
		render();
		when(client.isResized()).thenReturn(false);
		render();
		assertScene(0);
		when(client.isResized()).thenReturn(true);
		render();
		when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
		render();
		assertScene(0);
	}

	@Test
	public void respectsOtherChangesAndIgnoresLeftPanels()
	{
		render();
		renderWidth = 753;
		doReturn(new Point(10, 0)).when(panel).getCanvasLocation();
		render();
		assertEquals(753, renderWidth);
		assertEquals(0, x);
	}

	private void assertScene(int extra)
	{
		assertEquals(0, x);
		assertEquals(width - extra, renderWidth);
		if (!(client.getDrawCallbacks() instanceof SceneProjection))
		{
			return;
		}
		int overhang = SceneProjection.overhang(client);
		assertEquals(extra, overhang);
		int glWidth = renderWidth + 2 * overhang;
		assertEquals(width, glWidth - overhang);
		assertEquals(renderWidth / 2, glWidth / 2 - overhang);
	}

	@Test
	public void settingsAndMapUseNativeWidth()
	{
		for (int id : new int[]{InterfaceID.Settings.INFINITE, InterfaceID.Worldmap.UNIVERSE})
		{
			render();
			assertScene(204);
			Widget dialog = mock(Widget.class);
			when(client.getWidget(id)).thenReturn(dialog);
			render();
			assertScene(0);
			when(dialog.isHidden()).thenReturn(true);
			render();
			assertScene(204);
		}
	}

	@Test
	public void mainModalAndSoftwareRenderingUseNativeWidth()
	{
		render();
		assertScene(204);
		when(client.getComponentTable().get(InterfaceID.ToplevelPreEoc.MAINMODAL))
			.thenReturn(mock(net.runelite.api.WidgetNode.class));
		render();
		assertScene(0);
		when(client.getComponentTable().get(InterfaceID.ToplevelPreEoc.MAINMODAL)).thenReturn(null);
		render();
		assertScene(204);
		when(client.isGpu()).thenReturn(false);
		render();
		assertScene(0);
	}

	@Test
	public void packagedPluginWorksWithSelectedRenderer()
	{
		assertEquals(Boolean.getBoolean("extendedGpu"), client.getDrawCallbacks() instanceof SceneProjection);
		render();
		assertEquals(561, view.getWidth());
		finishFrame();
		assertEquals(765, view.getWidth());
	}

	@Test
	public void releasePickingWidthBeforeNextInterfaceTick()
	{
		render();
		assertScene(204);
		finishFrame();
		assertScene(0);
		verify(client, never()).invalidateStretching(true);
		render();
		assertScene(204);
	}

	private void finishFrame()
	{
		plugin.drawManager.processDrawComplete(() -> null);
	}

	@Test
	public void mapAndFairyRingsRefreshOnceAfterFullWidthFrame()
	{
		int count = 0;
		for (int id : new int[]{InterfaceID.Worldmap.WINDOW, InterfaceID.Fairyrings.ROOT_RECT0,
			InterfaceID.Worldmap.WINDOW})
		{
			render();
			assertScene(204);
			finishFrame();
			Widget dialog = mock(Widget.class);
			when(client.getWidget(id)).thenReturn(dialog);
			render();
			assertScene(0);
			verify(client, times(count)).invalidateStretching(true);
			finishFrame();
			count++;
			for (int i = 0; i < 3; i++)
			{
				render();
				assertScene(0);
				finishFrame();
			}
			verify(client, times(count)).invalidateStretching(true);
			verify(dialog, never()).setWidth(anyInt());
			verify(dialog, never()).setRelativeX(anyInt());
			verify(dialog, never()).revalidateScroll();
			when(dialog.isHidden()).thenReturn(true);
		}
		render();
		assertScene(204);
	}

	@Test
	public void shutdownCancelsPendingDialogRefresh()
	{
		when(client.getWidget(InterfaceID.Worldmap.UNIVERSE)).thenReturn(mock(Widget.class));
		render();
		plugin.shutDown();
		finishFrame();
		verify(client, never()).invalidateStretching(true);
	}

	@Test
	public void sceneAndPickingAgreeAtDifferentZoomLevels()
	{
		render();
		int extra = client.getDrawCallbacks() instanceof SceneProjection ? SceneProjection.overhang(client) : 0;
		for (int scale : new int[]{128, 512, 1024})
		{
			for (int mouse : new int[]{0, 80, 183, 280, 560})
			{
				double ray = (mouse - renderWidth / 2.0) / scale;
				double pixel = -extra + (renderWidth + 2 * extra) / 2.0 + ray * scale;
				assertEquals(mouse, pixel, 0.001);
			}
		}
	}
}


