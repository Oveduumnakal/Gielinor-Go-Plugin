/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Checks the cut glass of Glass silver's Summary page: how it is cut, and how scenes and creatures show in it. */
public class GlassCutTest
{
	private static final int SKY = 0x3060C0;
	private static final int GROUND = 0x806020;

	/** A sky over ground, which meet at the given height. */
	private static BufferedImage scene(int horizon)
	{
		BufferedImage scene = new BufferedImage(200, 120, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = scene.createGraphics();
		g.setColor(new Color(SKY));
		g.fillRect(0, 0, 200, horizon);
		g.setColor(new Color(GROUND));
		g.fillRect(0, horizon, 200, 120 - horizon);
		g.dispose();
		return scene;
	}

	private static BufferedImage ball(int left)
	{
		BufferedImage ball = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = ball.createGraphics();
		g.setColor(new Color(0x40A040));
		g.fillOval(left, 20, 60, 60);
		g.dispose();
		return ball;
	}

	private static int apart(int a, int b)
	{
		int sum = 0;
		for (int shift = 0; shift < 24; shift += 8)
			sum += Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF));

		return sum;
	}

	@Test
	public void trianglesFillTheSquareTheirPointsSpan()
	{
		Random random = new Random(1);
		List<double[]> points = new ArrayList<>(Arrays.asList(new double[] {0, 0}, new double[] {100, 0},
			new double[] {0, 100}, new double[] {100, 100}));
		for (int i = 0; i < 200; i++)
			points.add(new double[] {1 + 98 * random.nextDouble(), 1 + 98 * random.nextDouble()});

		double area = 0;
		for (int[] corners : Triangles.join(points))
		{
			double[] a = points.get(corners[0]);
			double[] b = points.get(corners[1]);
			double[] c = points.get(corners[2]);
			area += Math.abs(ShardSheet.area(new double[] {a[0], a[1], b[0], b[1], c[0], c[1]}, 6));
		}

		assertEquals("no gaps and nothing twice", 10_000, area, 0.01);
	}

	@Test
	public void aSceneKeepsItsShapesAndColoursAndIsWholeEverywhere()
	{
		GlassCut glass = GlassCut.scene(scene(60), 300, 180);
		BufferedImage shown = glass.show(scene(60), null);

		assertEquals(300, shown.getWidth());
		assertEquals(180, shown.getHeight());
		assertTrue("cut in " + glass.facets(), glass.facets() > 100);
		int off = 0;
		for (int y = 0; y < 180; y++)
		{
			for (int x = 0; x < 300; x++)
			{
				assertEquals("solid", 255, shown.getRGB(x, y) >>> 24);
				if (apart(shown.getRGB(x, y), y < 90 ? SKY : GROUND) > 150)
					off++;
			}
		}

		assertTrue("the horizon stays where it is: " + off, off < 300 * 180 / 50);
		assertNotEquals("facets catch the light differently", shown.getRGB(20, 20), shown.getRGB(200, 40));
	}

	@Test
	public void aCreatureStaysClearRoundItAndItsMovesUseTheSameGlass()
	{
		List<BufferedImage> moves = Arrays.asList(ball(15), ball(25));
		GlassCut glass = GlassCut.creature(moves, 150);

		for (BufferedImage move : moves)
		{
			BufferedImage shown = glass.show(move, null);
			assertEquals(150, shown.getWidth());
			assertEquals(0, shown.getRGB(1, 1) >>> 24);
			assertEquals(255, shown.getRGB(75, 75) >>> 24);
			assertTrue(apart(shown.getRGB(75, 75), 0x40A040) < 120);
		}
	}

	@Test
	public void aPaneFollowsTheMovingSceneAndNeverWritesWhatIsOnScreen()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilBox box = new PencilBox(jobs::add);
		BufferedImage first = scene(60);
		PencilBox.Drawing pane = box.pane("desert", first, 200, 120);
		assertEquals("the scene itself shows until the glass is there", 0.0, pane.shown(1_000), 0);
		assertSame(pane, box.pane("desert", scene(80), 200, 120));
		assertEquals("one picture at a time", 1, jobs.size());

		jobs.get(0).run();
		BufferedImage shown = pane.at(0);
		int before = shown.getRGB(100, 70);
		box.pane("desert", first, 200, 120);
		assertEquals("nothing new to show", 1, jobs.size());

		box.pane("desert", scene(90), 200, 120);
		jobs.get(1).run();
		assertEquals("left as it was", before, shown.getRGB(100, 70));
		assertTrue("sky now where there was ground", apart(pane.at(0).getRGB(100, 70), SKY) < 150);

		assertNotEquals("another size is cut anew", pane, box.pane("desert", first, 260, 156));
	}

	@Test
	public void aCreatureInGlassIsKeptApartFromItsDrawing()
	{
		PencilBox box = new PencilBox(Runnable::run);
		List<BufferedImage> one = Collections.singletonList(ball(20));
		PencilBox.Drawing glass = box.glassCreature("frog", one, 40);
		assertEquals(1, glass.size());
		assertNotEquals(glass, box.creature("frog", one, 40));
		assertSame(glass, box.glassCreature("frog", one, 40));
	}
}
