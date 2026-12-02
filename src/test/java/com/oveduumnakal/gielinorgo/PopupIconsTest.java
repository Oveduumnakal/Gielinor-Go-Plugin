/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks that every popup picture is bundled, square, transparent round its edge and painted in the middle. */
public class PopupIconsTest
{
	@Test
	public void everyPictureIsBundledAsATransparentSquare()
	{
		for (PopupIcons.Icon icon : PopupIcons.Icon.values())
		{
			BufferedImage image = PopupIcons.image(icon);
			assertNotNull(icon.name(), image);
			assertEquals(icon.name(), image.getWidth(), image.getHeight());
			assertEquals(icon.name(), 0, image.getRGB(0, 0) >>> 24);
			assertEquals(icon.name(), 0, image.getRGB(image.getWidth() - 1, image.getHeight() - 1) >>> 24);
			assertTrue(icon.name(), painted(image) > image.getWidth() * image.getHeight() / 5);
		}
	}

	private static int painted(BufferedImage image)
	{
		int count = 0;
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if (image.getRGB(x, y) >>> 24 > 200)
					count++;
			}
		}

		return count;
	}

	@Test
	public void noPictureKeepsAPinkFringe()
	{
		for (PopupIcons.Icon icon : PopupIcons.Icon.values())
		{
			BufferedImage image = PopupIcons.image(icon);
			for (int y = 0; y < image.getHeight(); y++)
			{
				for (int x = 0; x < image.getWidth(); x++)
				{
					int argb = image.getRGB(x, y);
					int red = argb >> 16 & 0xFF;
					int green = argb >> 8 & 0xFF;
					int blue = argb & 0xFF;
					boolean solid = argb >>> 24 > 200;
					assertTrue(icon + " " + x + "," + y, !(solid && red - green > 90 && blue - green > 90));
				}
			}
		}
	}

	@Test
	public void everyPageButPartyHasAPicture()
	{
		for (WindowTab tab : WindowTab.values())
		{
			if (tab == WindowTab.PARTY)
				assertNull(PopupIcons.of(tab));
			else
				assertNotNull(tab.name(), PopupIcons.of(tab));
		}
	}
}
