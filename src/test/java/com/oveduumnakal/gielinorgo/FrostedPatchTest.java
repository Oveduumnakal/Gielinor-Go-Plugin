/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Frosts a part of a white picture with black lines: it comes out dark and even, and nothing round it changes. */
public class FrostedPatchTest
{
	private static final Rectangle LABEL = new Rectangle(40, 20, 60, 20);

	private static int bright(int rgb)
	{
		return (rgb >> 16 & 0xFF) + (rgb >> 8 & 0xFF) + (rgb & 0xFF);
	}

	private static BufferedImage lined(int width, int height, int every)
	{
		BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < width * height; i++)
			picture.setRGB(i % width, i / width, i % width % every < 2 ? 0 : 0xFFFFFF);

		return picture;
	}

	private static BufferedImage frosted(BufferedImage behind, Rectangle at)
	{
		BufferedImage out = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = out.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, 200, 100);
		FrostedPatch.paint(g, LABEL, behind, at);
		g.dispose();
		return out;
	}

	@Test
	public void whiteTextCanBeReadOnItEvenOverSnow()
	{
		BufferedImage out = frosted(lined(200, 100, 200), new Rectangle(0, 0, 200, 100));
		int most = 0;
		for (int x = LABEL.x; x < LABEL.x + LABEL.width; x++)
			most = Math.max(most, bright(out.getRGB(x, LABEL.y + 10)));

		assertTrue("" + most, most < 330);
		assertEquals("only where the label is", 0xFFFFFFFF, out.getRGB(LABEL.x - 1, LABEL.y + 10));
	}

	@Test
	public void theLinesBehindAreGoneAndTheColourIsLeft()
	{
		BufferedImage out = frosted(lined(400, 200, 10), new Rectangle(0, 0, 200, 100));
		int least = 765;
		int most = 0;
		for (int x = LABEL.x; x < LABEL.x + LABEL.width; x++)
		{
			least = Math.min(least, bright(out.getRGB(x, LABEL.y + 10)));
			most = Math.max(most, bright(out.getRGB(x, LABEL.y + 10)));
		}

		assertTrue(least + " to " + most, most - least < 40);

		BufferedImage red = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = red.createGraphics();
		g.setColor(Color.RED);
		g.fillRect(0, 0, 200, 100);
		g.dispose();
		int rgb = frosted(red, new Rectangle(0, 0, 200, 100)).getRGB(LABEL.x + 20, LABEL.y + 10);
		assertTrue((rgb >> 16 & 0xFF) > (rgb & 0xFF) + 40);
	}
}
