/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Checks the stained glass of Glass silver's Summary: its pieces, its lead, and the light behind it. */
public class StainedGlassTest
{
	private static final String[] BIOMES = {"cave-dungeon", "coast-sea", "crypt-haunted", "desert", "forest-woodland",
		"grassland-farmland", "otherworldly", "snow-mountain", "swamp-jungle", "town-castle", "volcano-fire",
		"wilderness"};
	private static final int WIDTH = 240;
	private static final int HEIGHT = 132;
	private static final int SKY = 0x3060C0;
	private static final int GROUND = 0x806020;

	/** A sky over ground, with a square of another colour in the sky. */
	private static BufferedImage scene(int square)
	{
		BufferedImage scene = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = scene.createGraphics();
		g.setColor(new Color(SKY));
		g.fillRect(0, 0, WIDTH, HEIGHT / 2);
		g.setColor(new Color(GROUND));
		g.fillRect(0, HEIGHT / 2, WIDTH, HEIGHT / 2);
		g.setColor(new Color(square));
		g.fillRect(20, 20, 30, 30);
		g.dispose();
		return scene;
	}

	/** Four pieces: the sky left and right of the middle, and the ground likewise. */
	private static GlassPieces quarters()
	{
		int[] at = new int[WIDTH * HEIGHT];
		for (int i = 0; i < at.length; i++)
			at[i] = (i % WIDTH < WIDTH / 2 ? 0 : 1) + (i / WIDTH < HEIGHT / 2 ? 0 : 2);

		float[] sharp = new float[at.length];
		Arrays.fill(sharp, 1);
		return new GlassPieces(WIDTH, HEIGHT, at, sharp);
	}

	private static int apart(int a, int b)
	{
		int sum = 0;
		for (int shift = 0; shift < 24; shift += 8)
			sum += Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF));

		return sum;
	}

	private static int bright(int rgb)
	{
		return (rgb >> 16 & 0xFF) + (rgb >> 8 & 0xFF) + (rgb & 0xFF);
	}

	@Test
	public void coloursComeBackFromOklabAsTheyWere()
	{
		float[] lab = new float[3];
		for (int rgb = 0; rgb < 0x1000000; rgb += 0x010305)
		{
			Oklab.of(rgb, lab, 0);
			assertTrue(Integer.toHexString(rgb), apart(rgb, Oklab.rgb(lab[0], lab[1], lab[2])) <= 6);
		}
	}

	@Test
	public void everySceneHasGlassThatFitsIt() throws IOException
	{
		for (String biome : BIOMES)
		{
			GlassPieces pieces = GlassPieces.load(biome);
			assertEquals(biome, 480, pieces.width);
			assertEquals(biome, 264, pieces.height);
			assertTrue(biome + " " + pieces.count, pieces.count > 600 && pieces.count < 900);
			boolean[] used = new boolean[pieces.count];
			for (int piece : pieces.at)
				used[piece] = true;

			for (boolean each : used)
				assertTrue(biome, each);
		}

		StainedGlass window = StainedGlass.load("desert", 120, 66);
		assertTrue(window.pieces() > 600);
	}

	@Test(expected = IOException.class)
	public void aSceneWithoutGlassSaysSo() throws IOException
	{
		StainedGlass.load("no-such-place", 120, 66);
	}

	@Test
	public void piecesPackAndUnpackAndKeepTheirPlaceWhenDrawnLarger()
	{
		GlassPieces cut = quarters();
		GlassPieces again = GlassPieces.unpacked(cut.packed());
		assertArrayEquals(cut.at, again.at);

		GlassPieces large = again.grown(WIDTH * 2, HEIGHT * 2);
		assertEquals(4, large.count);
		assertEquals(0, large.at[20 * large.width + 20]);
		assertEquals(1, large.at[20 * large.width + large.width - 20]);
		assertEquals(2, large.at[(large.height - 20) * large.width + 20]);
		assertEquals(3, large.at[(large.height - 20) * large.width + large.width - 20]);
	}

	@Test
	public void leadRunsBetweenThePiecesAndTheirColoursStay()
	{
		StainedGlass window = new StainedGlass(scene(SKY), quarters(), WIDTH * 2, HEIGHT * 2);
		BufferedImage shown = window.show(scene(SKY), 0, null);

		assertEquals(WIDTH * 2, shown.getWidth());
		assertTrue("dark lead along the horizon", bright(shown.getRGB(100, HEIGHT)) < 200);
		assertTrue(apart(shown.getRGB(100, 60), SKY) < 200);
		assertTrue((shown.getRGB(100, 60) & 0xFF) > (shown.getRGB(100, 60) >> 16 & 0xFF));
		assertTrue((shown.getRGB(100, 200) & 0xFF) < (shown.getRGB(100, 200) >> 16 & 0xFF));
	}

	@Test
	public void theGlassCanBeSeenThroughALittleAndTheLeadHardly()
	{
		StainedGlass window = new StainedGlass(scene(SKY), quarters(), WIDTH * 2, HEIGHT * 2);
		int least = 255;
		int most = 0;
		for (long t = 0; t < StainedGlass.SUN_MS; t += 500)
		{
			BufferedImage shown = window.show(scene(SKY), t, null);
			int glass = shown.getRGB(100, 60) >>> 24;
			least = Math.min(least, glass);
			most = Math.max(most, glass);
			int lead = 0;
			for (int y = HEIGHT - 3; y <= HEIGHT + 3; y++)
				lead = Math.max(lead, shown.getRGB(100, y) >>> 24);

			assertTrue("lead " + lead, lead >= 230);
		}

		assertTrue("about a quarter: " + least, least >= 195 && least < 215);
		assertTrue("less in the sun: " + most, most > least + 10 && most < 250);
	}

	@Test
	public void whatMovesShowsThroughWhileTheLeadStays()
	{
		StainedGlass window = new StainedGlass(scene(SKY), quarters(), WIDTH * 2, HEIGHT * 2);
		BufferedImage before = window.show(scene(SKY), 0, null);
		BufferedImage after = window.show(scene(0xF0F0F0), 0, null);

		assertTrue("the square is seen", bright(after.getRGB(70, 70)) > bright(before.getRGB(70, 70)) + 100);
		assertTrue("its piece is lit", bright(after.getRGB(150, 100)) > bright(before.getRGB(150, 100)));
		assertEquals("the piece beside it is not", before.getRGB(400, 60), after.getRGB(400, 60));
		assertTrue("lead stays dark", bright(after.getRGB(100, HEIGHT)) < 200);
	}

	@Test
	public void sunlightCrossesAndComesBackToWhereItWas()
	{
		StainedGlass window = new StainedGlass(scene(SKY), quarters(), WIDTH, HEIGHT);
		int least = Integer.MAX_VALUE;
		int most = 0;
		for (long t = 0; t < StainedGlass.SUN_MS; t += 250)
		{
			int light = bright(window.show(scene(SKY), t, null).getRGB(60, 50));
			least = Math.min(least, light);
			most = Math.max(most, light);
		}

		assertTrue(least + " to " + most, most > least + 30);
		assertEquals(window.show(scene(SKY), 1_000, null).getRGB(60, 50),
			window.show(scene(SKY), 1_000 + StainedGlass.SUN_MS, null).getRGB(60, 50));
	}

	@Test
	public void aPaneFollowsTheMovingSceneAndNeverWritesWhatIsOnScreen()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilBox box = new PencilBox(jobs::add, jobs::add, null,
			(biome, width, height) -> new StainedGlass(scene(SKY), quarters(), width, height));
		BufferedImage first = scene(SKY);
		PencilBox.Drawing pane = box.pane("desert", first, 200, 110, 0);
		assertEquals("the scene itself shows until the glass is there", 0.0, pane.shown(1_000), 0);
		assertSame(pane, box.pane("desert", scene(GROUND), 200, 110, 0));
		assertEquals("one picture at a time", 1, jobs.size());

		jobs.get(0).run();
		BufferedImage shown = pane.at(0);
		int before = shown.getRGB(28, 28);
		box.pane("desert", first, 200, 110, 0);
		assertEquals("nothing new to show", 1, jobs.size());

		box.pane("desert", scene(0xF0F0F0), 200, 110, 0);
		jobs.get(1).run();
		assertEquals("left as it was", before, shown.getRGB(28, 28));
		assertTrue(bright(pane.at(0).getRGB(28, 28)) > bright(before) + 100);
		assertNotEquals("another size is made anew", pane, box.pane("desert", first, 260, 143, 0));
	}

	@Test
	public void glassThatCannotBeMadeIsNotTriedAgain()
	{
		int[] tried = new int[1];
		PencilBox box = new PencilBox(Runnable::run, Runnable::run, null, (biome, width, height) ->
		{
			tried[0]++;
			throw new IOException("broken");
		});
		assertEquals(0, box.pane("desert", scene(SKY), 200, 110, 0).size());
		assertEquals(0, box.pane("desert", scene(GROUND), 200, 110, 0).size());
		assertEquals(1, tried[0]);
	}
}
