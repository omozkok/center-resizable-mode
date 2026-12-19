package com.centerresizablemode;

import com.google.common.reflect.ClassPath;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import net.runelite.client.plugins.gpu.GpuPlugin;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

public class RendererClasspathTest
{
	@Test
	public void loadCompleteGpuPackageLikeRuneLite() throws IOException
	{
		Set<String> loaded = new HashSet<>();
		ClassLoader loader = GpuPlugin.class.getClassLoader();
		for (ClassPath.ClassInfo info : ClassPath.from(loader).getAllClasses())
		{
			if (info.getPackageName().equals(GpuPlugin.class.getPackageName()))
			{
				// Loading just GpuPlugin misses signed/unsigned conflicts with its helpers.
				Class<?> type = info.load();
				loaded.add(type.getSimpleName());
				org.junit.Assert.assertEquals(info.getName(),
					GpuPlugin.class.getProtectionDomain().getCodeSource(),
					type.getProtectionDomain().getCodeSource());
			}
		}
		assertTrue(loaded.contains("GpuPlugin"));
		assertTrue(loaded.contains("GLBuffer"));
		assertTrue(loaded.contains("Zone"));
	}
}
