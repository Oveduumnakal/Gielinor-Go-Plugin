/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

/** Paints the quick-nav bubbles in every window look and checks that something is drawn on each bubble. */
public class QuickNavRenderTest
{
	@Test
	public void everyLookPaintsEveryBubbleWithItsPicture()
	{
		Rectangle screen = new Rectangle(0, 0, 400, 300);
		Rectangle jar = new Rectangle(250, 130, 44, 44);
		for (WindowTheme theme : WindowTheme.values())
		{
			for (boolean storage : new boolean[] {true, false})
			{
				QuickNav nav = new QuickNav();
				double[] pointer = {jar.getCenterX(), jar.getCenterY()};
				nav.tick(0, MotionMode.OFF, jar, pointer, screen, true, storage);
				nav.tick(QuickNav.OPEN_MS, MotionMode.OFF, jar, pointer, screen, true, storage);
				List<QuickNav.Dot> dots = nav.frames(QuickNav.OPEN_MS + 1000);
				BufferedImage image = new BufferedImage(screen.width, screen.height, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = image.createGraphics();
				new QuickNavPainter(new BubblePainter()).paint(g, dots, WindowStyle.of(theme, 1.0));
				g.dispose();
				for (QuickNav.Dot dot : dots)
					assertTrue(theme + " " + dot.tab(), painted(image, dot));
			}
		}
	}

	private static boolean painted(BufferedImage image, QuickNav.Dot dot)
	{
		int cx = (int) Math.round(dot.x());
		int cy = (int) Math.round(dot.y());
		int r = dot.radius();
		for (int y = cy - r; y <= cy + r; y++)
		{
			for (int x = cx - r; x <= cx + r; x++)
			{
				if (Math.hypot(x - cx, y - cy) <= r && (image.getRGB(x, y) >>> 24) > 0)
					return true;
			}
		}

		return false;
	}
}
