/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.Test;

import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.WorldView;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Checks the shards a creature breaks into as it streams into the jar in a Tessellation look. */
public class ShardStreamTest
{
	private static final int ZOOM = 700;

	/** A packed colour: a mid green. */
	private static final int GREEN = 22 << 10 | 4 << 7 | 60;

	/** Two triangles side by side, one near the origin and one far from it, both standing upright. */
	private static ShardStream two(double[] place, int orientation)
	{
		float[][] vertices = {{0, 20, 0, 300, 320, 300}, {0, 0, -30, 0, 0, -30}, {0, 0, 0, 0, 0, 0}};
		int[][] corners = {{0, 3}, {1, 4}, {2, 5}};
		int[][] colors = {{GREEN, GREEN}, {GREEN, GREEN}, {-1, -1}};
		return ShardStream.of(vertices, corners, colors, null, place, orientation);
	}

	@Test
	public void theShardsStandWhereTheGameDrawsTheModel()
	{
		int[] yaws = {0, 1500, 4096, 9000};
		int[] orientations = {0, 512, 1300};
		for (int yaw : yaws)
		{
			for (int orientation : orientations)
				matchesTheGame(yaw, orientation);
		}
	}

	private static void matchesTheGame(int yaw, int orientation)
	{
		int pitch = 2048;
		double turn = yaw * 2 * Math.PI / JarLiveView.CAMERA_TURN;
		double down = pitch * 2 * Math.PI / JarLiveView.CAMERA_TURN;
		int[] eye = {6400 + (int) (900 * Math.cos(down) * Math.sin(turn)),
			6400 - (int) (900 * Math.cos(down) * Math.cos(turn)), -200 - (int) (900 * Math.sin(down))};
		Client client = mock(Client.class);
		WorldView world = mock(WorldView.class);
		when(world.isTopLevel()).thenReturn(true);
		when(client.getCameraX()).thenReturn(eye[0]);
		when(client.getCameraY()).thenReturn(eye[1]);
		when(client.getCameraZ()).thenReturn(eye[2]);
		when(client.getCameraYaw()).thenReturn(yaw);
		when(client.getCameraPitch()).thenReturn(pitch);
		when(client.getScale()).thenReturn(ZOOM);
		when(client.getViewportWidth()).thenReturn(800);
		when(client.getViewportHeight()).thenReturn(600);
		JarLiveView.Camera camera = new JarLiveView.Camera(new double[] {eye[0], eye[1], eye[2]},
			JarLiveView.radians(yaw), JarLiveView.radians(pitch), ZOOM, 400, 300);

		float[] x = {0, 20, 0};
		float[] up = {0, 0, -30};
		float[] north = {0, 0, 10};
		float[][] vertices = {x, up, north};
		int[][] corners = {{0}, {1}, {2}};
		int[][] colors = {{GREEN}, {GREEN}, {-1}};
		ShardStream stream = ShardStream.of(vertices, corners, colors, null, new double[] {6400, 6464, -200},
			orientation);
		double[][] at = stream.at(0, new double[] {0, 0, 0}).get(0).corners();
		int[] sx = new int[3];
		int[] sy = new int[3];
		Perspective.modelToCanvas(client, world, 3, 6400, 6464, -200, orientation, x, north, up, sx, sy);
		for (int corner = 0; corner < 3; corner++)
		{
			double[] mine = camera.canvas(at[corner][0], at[corner][1], at[corner][2]);
			String where = "yaw " + yaw + " orientation " + orientation + " corner " + corner;
			assertEquals(where, sx[corner], mine[0], 1.5);
			assertEquals(where, sy[corner], mine[1], 1.5);
		}
	}

	@Test
	public void theShardsNearestTheJarSetOffFirst()
	{
		ShardStream stream = two(new double[] {0, 0, 0}, 0);
		double[] mouth = {-40, 0, -20};
		List<ShardStream.Shard> start = stream.at(0, mouth);
		List<ShardStream.Shard> soon = stream.at(0.25, mouth);
		assertEquals(2, start.size());
		assertEquals(2, soon.size());
		assertNotEquals("the near one is on its way", firstX(start, 0), firstX(soon, 0));
		assertEquals("the far one waits", firstX(start, 1), firstX(soon, 1), 1e-9);
	}

	private static double firstX(List<ShardStream.Shard> shards, int index)
	{
		ShardStream.Shard shard = shards.get(index);
		return shard.corners()[0][0];
	}

	@Test
	public void everyShardIsInTheJarAtTheEnd()
	{
		ShardStream stream = two(new double[] {0, 0, 0}, 0);
		double[] mouth = {-40, 0, -20};
		assertEquals(0, stream.at(1.0, mouth).size());
		List<ShardStream.Shard> last = stream.at(0.97, mouth);
		assertEquals("only the far one is left", 1, last.size());
		ShardStream.Shard shard = last.get(0);
		assertTrue("fading into the jar", shard.opacity() < 0.5);
		double[] corner = shard.corners()[0];
		double gap = Math.hypot(corner[0] - mouth[0], corner[2] - mouth[2]);
		assertTrue("and close to the mouth, " + gap, gap < 30);
	}

	@Test
	public void aShardGlowsInItsOwnColourOnItsWay()
	{
		ShardStream stream = two(new double[] {0, 0, 0}, 0);
		double[] mouth = {-40, 0, -20};
		ShardStream.Shard before = stream.at(0, mouth).get(0);
		ShardStream.Shard after = stream.at(0.2, mouth).get(0);
		int still = before.rgb();
		int flying = after.rgb();
		assertEquals(PortraitPainter.color(GREEN).getRGB() & 0xFFFFFF, still);
		assertEquals(PortraitPainter.color(ModelAssembly.glow(GREEN, 1.0)).getRGB() & 0xFFFFFF, flying);
		assertNotEquals(still, flying);
	}

	@Test
	public void trianglesThatAreNotDrawnBreakIntoNothing()
	{
		float[][] vertices = {{0, 20, 0}, {0, 0, -30}, {0, 0, 0}};
		int[][] corners = {{0, 0, 0, 0}, {1, 1, 1, 9}, {2, 2, 2, 2}};
		int[][] colors = {{GREEN, GREEN, GREEN, GREEN}, {GREEN, GREEN, GREEN, GREEN}, {-1, -2, -1, -1}};
		byte[] transparencies = {0, 0, (byte) 255, 0};
		ShardStream stream = ShardStream.of(vertices, corners, colors, transparencies, new double[] {0, 0, 0}, 0);
		assertEquals("hidden, unseen and broken triangles are left out", 1, stream.size());
	}

	@Test
	public void colorsMixEvenly()
	{
		assertEquals(0x808080, ShardStream.mix(0x000000, 0xFFFFFF, 0.5), 0x010101);
		assertEquals(0x102030, ShardStream.mix(0x102030, 0xFFFFFF, 0));
		assertEquals(0xFFFFFF, ShardStream.mix(0x102030, 0xFFFFFF, 1));
	}

	@Test
	public void theShardsAreDrawnOnTheCanvas()
	{
		ShardStream stream = two(new double[] {6400, 6400, -200}, 0);
		JarLiveView.Camera camera = new JarLiveView.Camera(new double[] {6400, 5500, -700}, 0, 0.5, ZOOM, 200, 150);
		BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		int drawn = ShardStreamPainter.paint(g, stream.at(0.1, new double[] {6360, 6400, -220}), camera);
		g.dispose();
		assertEquals(2, drawn);
		int coloured = 0;
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
				coloured += image.getRGB(x, y) >>> 24 > 0 ? 1 : 0;
		}

		assertTrue("something was drawn: " + coloured, coloured > 20);
	}

	@Test
	public void aShardBehindTheCameraIsLeftOut()
	{
		ShardStream stream = two(new double[] {6400, 6400, -200}, 0);
		JarLiveView.Camera camera = new JarLiveView.Camera(new double[] {6400, 7500, -200}, 0, 0, ZOOM, 200, 150);
		BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		int drawn = ShardStreamPainter.paint(g, stream.at(0, new double[] {6360, 6400, -220}), camera);
		g.dispose();
		assertEquals(0, drawn);
	}
}
