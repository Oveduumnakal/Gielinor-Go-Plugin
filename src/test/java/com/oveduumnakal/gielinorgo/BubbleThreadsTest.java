/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Collections;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Checks the action bubbles in Sketch: a line runs to the bubble's place, and then the bubble is drawn there. */
public class BubbleThreadsTest
{
	private static final Point2D ORIGIN = new Point2D.Double(100, 200);
	private static final Point2D REST = new Point2D.Double(60, 60);
	private static final Rectangle PLACE = new Rectangle(36, 36, 48, 48);
	private static final Rectangle BETWEEN = new Rectangle(0, 90, 260, 170);
	private static final int SIZE = 260;

	private static BufferedImage paint(WindowTheme theme, double built, boolean flying)
	{
		BubbleFlight flight = BubbleFlight.of(ORIGIN, REST, -27, BubbleMotion.appear(0, 0, 0, MotionMode.FULL),
			(long) (built * BubbleMotion.APPEAR_MS), MotionMode.FULL);
		BubbleFrame.Disc disc = new BubbleFrame.Disc(BubbleKind.BATTLE, 60, 60, 15, 1.0, 1.0, 0, null, 0, false,
			false, 0, true);
		BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		new BubblePainter().paint(g, new BubbleFrame(Collections.singletonList(flying ? disc.flying(flight) : disc),
			null, 1, false), WindowStyle.of(theme, WindowAnimation.SKETCH, 1.0), 0);
		assertEquals(Color.WHITE, g.getColor());
		g.dispose();
		return image;
	}

	private static int painted(BufferedImage image, Rectangle box)
	{
		int count = 0;
		for (int y = box.y; y < box.y + box.height; y++)
			for (int x = box.x; x < box.x + box.width; x++)
				count += image.getRGB(x, y) >>> 24 > 60 ? 1 : 0;

		return count;
	}

	@Test
	public void aLineRunsFromTheCreatureBeforeAnythingIsAtTheBubblesPlace()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			BufferedImage early = paint(theme, 0.2, true);
			assertTrue(theme.toString(), painted(early, BETWEEN) > 20);
			assertEquals(theme.toString(), 0, painted(early, PLACE));
			assertEquals(theme.toString(), 0, painted(paint(theme, 0, true), new Rectangle(0, 0, SIZE, SIZE)));
		}
	}

	@Test
	public void theBubbleIsDrawnAtItsPlaceAndTheLineIsGone()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			BufferedImage late = paint(theme, 0.75, true);
			assertEquals(theme.toString(), 0, painted(late, BETWEEN));
			assertTrue(theme.toString(), painted(late, PLACE) > 600);
		}
	}

	@Test
	public void allButDoneItLooksLikeTheBubbleItself()
	{
		BufferedImage whole = paint(WindowTheme.FIELD_JOURNAL, 1, false);
		BufferedImage late = paint(WindowTheme.FIELD_JOURNAL, 0.998, true);
		int far = 0;
		for (int y = 50; y < 70; y++)
			for (int x = 50; x < 70; x++)
				for (int shift = 0; shift < 24; shift += 8)
					far = Math.max(far, Math.abs((whole.getRGB(x, y) >> shift & 0xFF)
						- (late.getRGB(x, y) >> shift & 0xFF)));

		assertTrue("off by " + far, far < 40);
	}
}
