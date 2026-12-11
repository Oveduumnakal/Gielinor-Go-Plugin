/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** Checks the burst that pops out of a jar on a catch. */
public class JarBurstTest
{
	@Test
	public void everyJarHasItsOwnTheme()
	{
		for (JarType type : JarType.values())
		{
			List<JarBurst.Layer> layers = JarBurst.theme(type);
			assertFalse(type + " has a burst", layers.isEmpty());
			for (JarBurst.Layer layer : layers)
			{
				assertTrue(layer.count() > 0);
				assertTrue(layer.colors().length > 0);
			}
		}
	}

	@Test
	public void themesMatchTheirJars()
	{
		assertEquals(JarBurst.Shape.DROP, firstShape(JarType.TIDE));
		assertEquals(JarBurst.Shape.BUBBLE, firstShape(JarType.VENOM));
		assertEquals(JarBurst.Shape.GLOW, firstShape(JarType.EMBER));
		assertEquals(JarBurst.Shape.RAY, firstShape(JarType.BLESSED));
		assertEquals(JarBurst.Shape.FEATHER, firstShape(JarType.ARCHER));
		assertEquals(JarBurst.Shape.CHIP, firstShape(JarType.CAVE));
	}

	private static JarBurst.Shape firstShape(JarType type)
	{
		JarBurst.Layer first = JarBurst.theme(type).get(0);
		return first.shape();
	}

	@Test
	public void theSameSeedPlaysTheSameBurstOnEveryFrame()
	{
		List<JarBurst.Particle> first = JarBurst.at(JarType.RUNE, false, 0.4, 7);
		List<JarBurst.Particle> again = JarBurst.at(JarType.RUNE, false, 0.4, 7);
		List<JarBurst.Particle> other = JarBurst.at(JarType.RUNE, false, 0.4, 8);
		assertEquals(first.size(), again.size());
		for (int i = 0; i < first.size(); i++)
		{
			JarBurst.Particle mine = first.get(i);
			JarBurst.Particle copy = again.get(i);
			assertEquals(mine.x(), copy.x(), 0);
			assertEquals(mine.y(), copy.y(), 0);
		}

		JarBurst.Particle mine = first.get(1);
		JarBurst.Particle theirs = other.get(1);
		assertNotEquals(mine.x(), theirs.x(), 1e-9);
	}

	@Test
	public void theBurstStartsAtTheMouthAndSpreadsOut()
	{
		for (JarBurst.Particle p : JarBurst.at(JarType.BRONZE, false, 0.0, 3))
		{
			assertEquals(0.0, p.x(), 1e-9);
			assertEquals(0.0, p.y(), 1e-9);
		}

		double far = 0;
		for (JarBurst.Particle p : JarBurst.at(JarType.BRONZE, false, 0.5, 3))
			far = Math.max(far, Math.hypot(p.x(), p.y()));

		assertTrue("spreads to about a jar height", far > 0.5 && far < 3);
	}

	@Test
	public void aGildedCatchAddsGold()
	{
		List<JarBurst.Particle> plain = JarBurst.at(JarType.IRON, false, 0.2, 5);
		List<JarBurst.Particle> gold = JarBurst.at(JarType.IRON, true, 0.2, 5);
		assertTrue(gold.size() > plain.size());
		assertTrue(gold.stream().anyMatch(p -> p.color() == 0xFFD700 || p.color() == 0xFFF3A0));
	}

	@Test
	public void theBurstFadesAndEnds()
	{
		assertTrue(JarBurst.at(JarType.MYSTIC, false, -0.1, 1).isEmpty());
		assertTrue(JarBurst.at(JarType.MYSTIC, false, 1.1, 1).isEmpty());
		for (JarBurst.Particle p : JarBurst.at(JarType.MYSTIC, true, 0.98, 1))
			assertTrue(p.alpha() < 0.2);
	}

	@Test
	public void everyBurstPaintsWithoutError()
	{
		BufferedImage image = new BufferedImage(120, 120, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		for (JarType type : JarType.values())
		{
			for (double t = 0; t <= 1; t += 0.1)
				JarBurstPainter.paint(g, JarBurst.at(type, true, t, 2), 60, 60, 30, 1.0);
		}

		g.dispose();
		boolean drawn = false;
		for (int x = 0; x < 120 && !drawn; x++)
		{
			for (int y = 0; y < 120 && !drawn; y++)
				drawn = (image.getRGB(x, y) >>> 24) != 0;
		}

		assertTrue(drawn);
	}
}
