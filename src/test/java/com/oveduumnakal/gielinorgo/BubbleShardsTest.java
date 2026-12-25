/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks the action bubbles of the Tessellation looks: how their shards fly, and that only the drawing changes. */
public class BubbleShardsTest
{
	private static final Point2D ORIGIN = new Point2D.Double(100, 200);
	private static final Point2D REST = new Point2D.Double(60, 60);
	private static final int SIZE = 260;

	private static BubbleFlight flight(long now)
	{
		return BubbleFlight.of(ORIGIN, REST, -27, BubbleMotion.appear(0, 0, 0, MotionMode.FULL), now, MotionMode.FULL);
	}

	private static BubbleFrame.Disc disc(BubbleFlight flight)
	{
		return new BubbleFrame.Disc(BubbleKind.BATTLE, 60, 60, 15, 1.0, 1.0, 0, null, 0, false, false, 0, true)
			.flying(flight);
	}

	private static BufferedImage paint(WindowAnimation animation, BubbleFrame.Disc disc)
	{
		BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		new BubblePainter().paint(g, new BubbleFrame(Collections.singletonList(disc), null, 1, false),
			WindowStyle.of(WindowTheme.RUNELITE_DARK, animation, 1.0), 0);
		g.dispose();
		return image;
	}

	private static int painted(BufferedImage image, Rectangle box)
	{
		int count = 0;
		for (int y = box.y; y < box.y + box.height; y++)
			for (int x = box.x; x < box.x + box.width; x++)
				count += image.getRGB(x, y) >>> 24 > 0 ? 1 : 0;

		return count;
	}

	@Test
	public void aBubbleFliesOnlyWhileItIsOnItsWayAndThingsMayMove()
	{
		Tween out = BubbleMotion.appear(0, 0, 0, MotionMode.FULL);
		assertEquals(0.5, flight(BubbleMotion.APPEAR_MS / 2).built(), 1e-9);
		assertNull(flight(BubbleMotion.APPEAR_MS));
		assertNull(BubbleFlight.of(ORIGIN, REST, 0, out, 100, MotionMode.REDUCED));
		Tween back = BubbleMotion.retract(1, 0, 2, MotionMode.FULL);
		assertNull(BubbleFlight.of(ORIGIN, REST, 0, back, 0, MotionMode.FULL));
		assertNotNull(BubbleFlight.of(ORIGIN, REST, 0, back, 100, MotionMode.FULL));
	}

	@Test
	public void turningRoundPartWayDoesNotMakeTheShardsJump()
	{
		Tween out = BubbleMotion.appear(0, 0, 0, MotionMode.FULL);
		long turn = 200;
		Tween back = BubbleMotion.retract(BubbleMotion.clamp(out.value(turn)), turn, 2, MotionMode.FULL)
			.continuing(out, turn);
		assertEquals(out.steady(turn), back.steady(turn), 1e-9);
		assertEquals(0.0, back.steady(turn + BubbleMotion.RETRACT_MS), 1e-9);
		Tween again = BubbleMotion.appear(BubbleMotion.clamp(back.value(turn + 50)), turn + 50, 0, MotionMode.FULL)
			.continuing(back, turn + 50);
		assertEquals(back.steady(turn + 50), again.steady(turn + 50), 1e-9);
		assertEquals(1.0, again.steady(turn + 50 + BubbleMotion.APPEAR_MS), 1e-9);
	}

	@Test
	public void theShardsLeaveOneAfterAnotherAndAllLand()
	{
		assertEquals(0.0, BubbleShards.flown(0.0, 0.0), 1e-9);
		assertTrue(BubbleShards.flown(0.4, 0.0) > 0.5);
		assertEquals(0.0, BubbleShards.flown(0.4, 1.0), 1e-9);
		assertEquals(1.0, BubbleShards.flown(1.0, 1.0), 1e-9);
	}

	@Test
	public void partWayTheShardsAreSpreadBetweenTheSourceAndTheRestingPlace()
	{
		Rectangle between = new Rectangle(0, 90, SIZE, SIZE - 90);
		BufferedImage shards = paint(WindowAnimation.SHARD, disc(flight(200)));
		assertTrue(painted(shards, between) > 50);
		assertEquals("nothing before it leaves", 0, painted(paint(WindowAnimation.SHARD, disc(flight(0))),
			new Rectangle(0, 0, SIZE, SIZE)));
		BufferedImage landing = paint(WindowAnimation.SHARD, disc(flight(499)));
		assertEquals("all but landed, it covers its place", 0xFF, landing.getRGB(60, 60) >>> 24, 80);
		assertEquals(0, painted(landing, new Rectangle(0, 150, SIZE, SIZE - 150)));
	}

	@Test
	public void theFadingLooksPaintTheBubbleAsBefore()
	{
		BufferedImage plain = paint(WindowAnimation.SMOOTH, disc(null));
		BufferedImage flying = paint(WindowAnimation.SMOOTH, disc(flight(200)));
		for (int y = 0; y < SIZE; y++)
			for (int x = 0; x < SIZE; x++)
				assertEquals(plain.getRGB(x, y), flying.getRGB(x, y));
	}

	@Test
	public void theGlassReadsTheSceneWhereTheBubbleComesToRest()
	{
		List<Rectangle> asked = new ArrayList<>();
		BubblePainter painter = new BubblePainter(() -> null, (surface, box) ->
		{
			asked.add(box);
			return null;
		});
		BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.translate(7, 9);
		AffineTransform before = g.getTransform();
		WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_GLASS, WindowAnimation.SHARD, 1.0);
		painter.paint(g, new BubbleFrame(Collections.singletonList(disc(null)), null, 1, false), style, 0);
		painter.paint(g, new BubbleFrame(Collections.singletonList(disc(flight(200))), null, 1, false), style, 0);
		assertEquals(before, g.getTransform());
		assertEquals(Color.WHITE, g.getColor());
		g.dispose();
		assertEquals(2, asked.size());
		assertEquals(asked.get(0), asked.get(1));
	}

	@Test
	public void quickNavBubblesFlyTooAndRestWhereTheyDid()
	{
		Rectangle screen = new Rectangle(0, 0, SIZE, SIZE);
		Rectangle jar = new Rectangle(120, 100, 44, 44);
		double[] pointer = {jar.getCenterX(), jar.getCenterY()};
		QuickNav nav = new QuickNav();
		nav.tick(0, MotionMode.FULL, jar, pointer, screen, true, true);
		nav.tick(QuickNav.OPEN_MS, MotionMode.FULL, jar, pointer, screen, true, true);
		List<QuickNav.Dot> flying = nav.frames(QuickNav.OPEN_MS + 200);
		QuickNav.Dot first = flying.get(0);
		assertNotNull(first.flight());
		Point2D rest = first.flight().rest();
		assertEquals(first.restX(), rest.getX(), 1e-9);
		for (QuickNav.Dot dot : nav.frames(QuickNav.OPEN_MS + 5_000))
			assertNull(dot.flight());

		BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		WindowStyle shard = WindowStyle.of(WindowTheme.RUNELITE_DARK, WindowAnimation.SHARD, 1.0);
		new QuickNavPainter(new BubblePainter()).paint(g, flying, shard);
		g.dispose();
		assertTrue(painted(image, screen) > 50);
	}
}
