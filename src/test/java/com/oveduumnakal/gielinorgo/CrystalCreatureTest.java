/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Glass silver's creatures: how a model is cut into facets, how light moves over them, and when they are made anew. */
public class CrystalCreatureTest
{
	private static final int RED = (0 << 10) | (7 << 7) | 50;
	private static final int BLUE = (42 << 10) | (7 << 7) | 50;
	private static final int SIDE = 160;
	private static final int ROUND = 8;
	private static final int RINGS = 6;

	/** Makes a ball of flat red faces, its lower half in another colour, moved to the side. */
	private static PortraitPainter.Mesh ball(int lower, float aside)
	{
		int vertices = (RINGS + 1) * ROUND;
		float[] x = new float[vertices];
		float[] y = new float[vertices];
		float[] z = new float[vertices];
		int[][] corners = new int[3][RINGS * ROUND * 2];
		int[][] colors = new int[3][RINGS * ROUND * 2];
		for (int ring = 0; ring <= RINGS; ring++)
		{
			for (int i = 0; i < ROUND; i++)
			{
				double down = Math.PI * (ring + 0.5) / (RINGS + 1);
				double round = 2 * Math.PI * i / ROUND;
				int v = ring * ROUND + i;
				x[v] = (float) (50 * Math.sin(down) * Math.cos(round)) + aside;
				y[v] = (float) (-50 - 50 * Math.cos(down));
				z[v] = (float) (50 * Math.sin(down) * Math.sin(round));
			}
		}

		int t = 0;
		for (int ring = 0; ring < RINGS; ring++)
		{
			for (int i = 0; i < ROUND; i++)
			{
				int a = ring * ROUND + i;
				int b = ring * ROUND + (i + 1) % ROUND;
				t = face(corners, colors, t, new int[] {a, b, a + ROUND}, ring < RINGS / 2 ? RED : lower);
				t = face(corners, colors, t, new int[] {b, b + ROUND, a + ROUND}, ring < RINGS / 2 ? RED : lower);
			}
		}

		return new PortraitPainter.Mesh(x, y, z, corners, colors, null);
	}

	private static int face(int[][] corners, int[][] colors, int at, int[] face, int color)
	{
		for (int c = 0; c < 3; c++)
			corners[c][at] = face[c];

		colors[0][at] = color;
		colors[1][at] = color;
		colors[2][at] = PortraitPainter.FLAT;
		return at + 1;
	}

	private static List<PortraitPainter.Mesh> one(PortraitPainter.Mesh mesh)
	{
		return Collections.singletonList(mesh);
	}

	private static CrystalCut cut(PortraitPainter.Mesh mesh, double least)
	{
		return new CrystalCut(mesh, PortraitPainter.framed(one(mesh), SIDE).get(0), least);
	}

	private static int[] pixels(BufferedImage image)
	{
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}

	@Test
	public void everyFaceIsAFacetUnlessItIsTooSmall()
	{
		PortraitPainter.Mesh ball = ball(RED, 0);
		assertEquals(ball.triangles(), cut(ball, 0).count);

		int fewer = cut(ball, 2_000).count;
		assertTrue("small faces join: " + fewer, fewer < ball.triangles() / 2 && fewer > 1);
	}

	@Test
	public void facesOfAnotherColourStayApartHoweverSmall()
	{
		CrystalCut cut = cut(ball(BLUE, 0), 1e9);
		assertEquals(2, cut.count);
		assertNotEquals(cut.facet[0], cut.facet[cut.facet.length - 1]);
	}

	@Test
	public void theShadowUnderAModelIsLeftOut()
	{
		PortraitPainter.Mesh ball = ball(RED, 0);
		int v = ball.vertices();
		int t = ball.triangles();
		float[] x = Arrays.copyOf(ball.x, v + 3);
		float[] y = Arrays.copyOf(ball.y, v + 3);
		float[] z = Arrays.copyOf(ball.z, v + 3);
		x[v] = -60;
		x[v + 1] = 60;
		z[v + 2] = 60;
		y[v] = 10;
		y[v + 1] = 10;
		y[v + 2] = 10;
		int[][] corners = new int[3][];
		int[][] colors = new int[3][];
		for (int c = 0; c < 3; c++)
		{
			corners[c] = Arrays.copyOf(ball.corners[c], t + 1);
			colors[c] = Arrays.copyOf(ball.colors[c], t + 1);
		}

		face(corners, colors, t, new int[] {v, v + 1, v + 2}, 10);
		CrystalCut cut = cut(new PortraitPainter.Mesh(x, y, z, corners, colors, null), 0);
		assertEquals(CrystalCut.NONE, cut.facet[t]);
		assertEquals(t, cut.count);
	}

	/** Puts a red ball in a larger blue one whose faces are as solid as told, its walls and its floor. */
	private static PortraitPainter.Mesh wrapped(double inside, double walls, double floor)
	{
		PortraitPainter.Mesh inner = ball(RED, 0);
		PortraitPainter.Mesh outer = ball(BLUE, 0);
		int v = inner.vertices();
		int t = inner.triangles();
		float[] x = Arrays.copyOf(inner.x, 2 * v);
		float[] y = Arrays.copyOf(inner.y, 2 * v);
		float[] z = Arrays.copyOf(inner.z, 2 * v);
		for (int i = 0; i < v; i++)
		{
			x[v + i] = outer.x[i] * 2;
			y[v + i] = (outer.y[i] + 50) * 2 - 50;
			z[v + i] = outer.z[i] * 2;
		}

		int[][] corners = new int[3][];
		int[][] colors = new int[3][];
		byte[] missing = new byte[2 * t];
		for (int c = 0; c < 3; c++)
		{
			corners[c] = Arrays.copyOf(inner.corners[c], 2 * t);
			colors[c] = Arrays.copyOf(inner.colors[c], 2 * t);
			for (int i = 0; i < t; i++)
				corners[c][t + i] = outer.corners[c][i] + v;
		}

		for (int i = 0; i < t; i++)
		{
			face(corners, colors, t + i, new int[] {corners[0][t + i], corners[1][t + i], corners[2][t + i]}, BLUE);
			missing[i] = (byte) Math.round(255 * (1 - inside));
			missing[t + i] = (byte) Math.round(255 * (1 - (outer.y[outer.corners[0][i]] < -20 ? walls : floor)));
		}

		return new PortraitPainter.Mesh(x, y, z, corners, colors, missing);
	}

	@Test
	public void whatIsInASeeThroughPartShowsThroughIt()
	{
		BufferedImage bare = new CrystalCreature(one(wrapped(1, 0, 0)), SIDE, false).show(0, 0, null);
		BufferedImage shown = new CrystalCreature(one(wrapped(1, 0.2, 0.2)), SIDE, false).show(0, 0, null);
		int middle = shown.getRGB(SIDE / 2, SIDE / 2);
		assertTrue("the red ball is seen", (middle >> 16 & 0xFF) > (middle & 0xFF));
		assertTrue("and is as solid as ever", middle >>> 24 > 200);

		int clear = 0;
		for (int argb : pixels(shown))
			clear += argb >>> 24 > 40 && argb >>> 24 < 200 && (argb & 0xFF) > (argb >> 16 & 0xFF) ? 1 : 0;

		assertTrue("clear blue round it: " + clear, clear > SIDE * SIDE / 5);
		assertFalse(Arrays.equals(pixels(bare), pixels(shown)));
	}

	@Test
	public void aBlockOfJellyIsClearOnAllSides()
	{
		CrystalCut cut = cut(wrapped(1, 0.2, 0.2), 0);
		CrystalCut floored = cut(wrapped(1, 0.2, 0.5), 0);
		int half = cut.facet.length / 2;
		for (int t = 0; t < cut.facet.length; t++)
		{
			assertEquals("face " + t, t >= half, cut.clear(cut.facet[t]));
			assertEquals("the thicker floor too, face " + t, t >= half, floored.clear(floored.facet[t]));
		}
	}

	@Test
	public void aCreatureWithNothingSolidStaysSolidCrystal()
	{
		CrystalCut cut = cut(wrapped(0.25, 0.2, 0.2), 0);
		for (int k = 0; k < cut.count; k++)
			assertFalse(cut.clear(k));
	}

	@Test
	public void solidFacesAreNeverClearAndAFaintGlowIsLeftOut()
	{
		CrystalCut joined = cut(ball(RED, 0), 2_000);
		for (int k = 0; k < joined.count; k++)
			assertEquals(1f, joined.solid[k], 0);

		CrystalCut glowing = cut(wrapped(1, 0.05, 0.05), 0);
		assertEquals(CrystalCut.NONE, glowing.facet[glowing.facet.length - 1]);
		assertFalse(CrystalCut.mayBeClear(wrapped(1, 0.05, 0.05)));
		assertTrue(CrystalCut.mayBeClear(wrapped(1, 0.2, 0.2)));
	}

	@Test
	public void itStandsWhereThePlainPictureStands()
	{
		List<PortraitPainter.Mesh> poses = Arrays.asList(ball(RED, 0), ball(RED, 40));
		List<BufferedImage> plain = PortraitPainter.paintAll(poses, SIDE);
		CrystalCreature crystal = new CrystalCreature(poses, SIDE, false);
		for (int pose = 0; pose < 2; pose++)
		{
			BufferedImage shown = crystal.show(pose, 0, null);
			int apart = 0;
			for (int y = 0; y < SIDE; y++)
			{
				for (int x = 0; x < SIDE; x++)
				{
					boolean solid = plain.get(pose).getRGB(x, y) >>> 24 > 250;
					apart += solid && shown.getRGB(x, y) >>> 24 < 200 ? 1 : 0;
					apart += plain.get(pose).getRGB(x, y) == 0 && shown.getRGB(x, y) >>> 24 > 200 ? 1 : 0;
				}
			}

			assertTrue("pose " + pose + ": " + apart, apart < 20);
		}
	}

	@Test
	public void edgesKeepTheColourOfTheirFacet()
	{
		CrystalCreature crystal = new CrystalCreature(one(ball(RED, 0)), SIDE, false);
		for (long t = 0; t < CrystalCreature.LIGHT_MS; t += 500)
		{
			int pale = 0;
			int all = 0;
			for (int argb : pixels(crystal.show(0, t, null)))
			{
				if (argb >>> 24 < 200)
					continue;

				all++;
				int red = argb >> 16 & 0xFF;
				pale += red - Math.min(argb >> 8 & 0xFF, argb & 0xFF) < red / 4 ? 1 : 0;
			}

			assertTrue("whitish spots at " + t + ": " + pale + " of " + all, pale < all / 8);
		}
	}

	@Test
	public void theLightMovesAndComesRound()
	{
		CrystalCreature crystal = new CrystalCreature(one(ball(RED, 0)), SIDE, false);
		int[] first = pixels(crystal.show(0, 0, null));
		assertFalse(Arrays.equals(first, pixels(crystal.show(0, CrystalCreature.LIGHT_MS / 2, null))));
		assertArrayEquals(first, pixels(crystal.show(0, CrystalCreature.LIGHT_MS, null)));
	}

	@Test
	public void aFaintedCreatureHasNoColours()
	{
		for (int argb : pixels(new CrystalCreature(one(ball(BLUE, 0)), SIDE, true).show(0, 0, null)))
		{
			int red = argb >> 16 & 0xFF;
			assertTrue(Integer.toHexString(argb), Math.abs(red - (argb & 0xFF)) < 4
				&& Math.abs(red - (argb >> 8 & 0xFF)) < 4);
		}
	}

	@Test
	public void itFollowsTheCreatureAndNeverWritesWhatIsOnScreen()
	{
		List<Runnable> jobs = new ArrayList<>();
		PencilBox box = new PencilBox(jobs::add, jobs::add, null);
		List<PortraitPainter.Mesh> still = one(ball(RED, 0));
		PencilBox.Drawing crystal = box.crystal("a", still, SIDE, 0, 0, false);
		assertEquals("the plain picture shows until it is cut", 0.0, crystal.shown(1_000), 0);
		assertSame(crystal, box.crystal("a", still, SIDE, 0, 900, false));
		assertEquals("one picture at a time", 1, jobs.size());

		jobs.get(0).run();
		BufferedImage shown = crystal.at(0);
		int[] before = pixels(shown);
		box.crystal("a", still, SIDE, 0, 10, false);
		assertEquals("nothing new to show", 1, jobs.size());

		box.crystal("a", still, SIDE, 0, 3_000, false);
		jobs.get(1).run();
		assertNotSame(shown, crystal.at(0));
		assertArrayEquals("left as it was", before, pixels(shown));

		List<PortraitPainter.Mesh> moving = Arrays.asList(ball(RED, 0), ball(RED, 40));
		assertSame("it starts to move", crystal, box.crystal("a", moving, SIDE, 1, 3_000, false));
		jobs.get(2).run();
		assertFalse(Arrays.equals(before, pixels(crystal.at(0))));

		PencilBox.Drawing larger = box.crystal("a", moving, SIDE + 40, 1, 3_000, false);
		assertNotSame(crystal, larger);
		assertSame("the old picture is kept meanwhile", crystal.at(0), larger.at(0));
		jobs.get(3).run();
		assertEquals(SIDE + 40, larger.at(0).getWidth());
	}

	/** Makes a small model with a face as wide as told in front of another. */
	private static PortraitPainter.Mesh reaching(float wide)
	{
		float[] x = {-20, 20, 0, -wide, wide, 0};
		float[] y = {-100, -100, 0, -100, -100, 0};
		float[] z = {0, 0, 0, 5, 5, 5};
		int[][] corners = {{0, 3}, {1, 4}, {2, 5}};
		int[][] colors = {{RED, RED}, {RED, RED}, {PortraitPainter.FLAT, PortraitPainter.FLAT}};
		return new PortraitPainter.Mesh(x, y, z, corners, colors, null);
	}

	@Test
	public void nothingOfTheOldPosesStaysWhenACreatureStopsMoving()
	{
		PencilBox box = new PencilBox(Runnable::run, Runnable::run, null);
		List<PortraitPainter.Mesh> still = one(reaching(20));
		for (int i = 0; i < 4; i++)
			box.crystal("a", Arrays.asList(reaching(20), reaching(48)), SIDE, 1, i * 400, false);

		for (int i = 4; i < 9; i++)
		{
			int[] shown = pixels(box.crystal("a", still, SIDE, 0, i * 400, false).at(0));
			assertArrayEquals("at " + i, pixels(new CrystalCreature(still, SIDE, false).show(0, i * 400, null)), shown);
		}
	}

	/** Paints the Summary once everything on it has come to rest. */
	private static int[] summary(WindowTheme theme, PortraitPainter.Mesh shape, IdleStrip moving)
	{
		PartyRig rig = new PartyRig();
		rig.theme = theme;
		rig.motion = moving == null ? MotionMode.OFF : MotionMode.FULL;
		rig.shape = shape;
		Gson gson = new Gson();
		PencilBox pencils = new PencilBox(Runnable::run, Runnable::run, biome -> BiomeLoop.load(gson, biome));
		rig.pages.scenery(new SummaryScene(BiomeTable.bundled(gson), BiomePlayer.bundled(Runnable::run, gson),
			() -> true, pencils));
		rig.pages.idle((species, npcId) -> moving);
		rig.publish(PartyRig.state(PartyRig.team(4)), true);
		rig.open();
		rig.click("row:0");
		for (int i = 0; i < 40; i++)
		{
			rig.now += 50;
			rig.paint();
		}

		return pixels(rig.paint());
	}

	@Test
	public void onlyGlassSilverShowsIt()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			int[] with = summary(theme, ball(RED, 0), null);
			int[] without = summary(theme, null, null);
			long apart = apart(with, without);
			assertEquals(theme + ": " + apart, theme.glass(), apart > 500);
			assertTrue(theme + ": " + apart, theme.glass() || apart == 0);
		}
	}

	private static long apart(int[] one, int[] other)
	{
		long apart = 0;
		for (int i = 0; i < one.length; i++)
			apart += one[i] == other[i] ? 0 : 1;

		return apart;
	}

	@Test
	public void aMovingCreatureIsCutFromTheShapesOfItsLoop()
	{
		List<PortraitPainter.Mesh> poses = Arrays.asList(ball(RED, 0), ball(RED, 10));
		List<BufferedImage> pictures = PortraitPainter.paintAll(poses, PortraitService.SIZE);
		long[] millis = {500, 500};
		int[] with = summary(WindowTheme.RUNELITE_GLASS, null, new IdleStrip(pictures, millis, poses));
		int[] without = summary(WindowTheme.RUNELITE_GLASS, null, new IdleStrip(pictures, millis));
		assertTrue(apart(with, without) > 500);
	}
}
