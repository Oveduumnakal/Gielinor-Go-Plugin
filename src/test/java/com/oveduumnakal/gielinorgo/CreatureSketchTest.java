/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks what a creature's faces show while it is drawn in Sketch: nothing, paper, or their own colours. */
public class CreatureSketchTest
{
	private static final short PAPER = 5500;
	private static final short OWN = (short) 43000;
	private static final float[] KEYS = {0f, 0.5f, 1f};

	private static CreatureSketch sketch(CreatureSketch.Kind kind, boolean... shadow)
	{
		return new CreatureSketch(kind, PAPER, KEYS, KEYS, shadow.length == 0 ? new boolean[3] : shadow);
	}

	@Test
	public void eachDrawingStartsAndEndsWholeOrGone()
	{
		for (CreatureSketch.Kind kind : CreatureSketch.Kind.values())
		{
			for (float key : KEYS)
			{
				double before = kind.leaves() ? 1.0 : 0.0;
				assertEquals(kind + " starts", before, CreatureSketch.sheet(kind, key, 0), 1e-9);
				assertEquals(kind + " starts", before, CreatureSketch.colour(kind, key, 0), 1e-9);
				assertEquals(kind + " ends", 1.0 - before, CreatureSketch.sheet(kind, key, 1), 1e-9);
				assertEquals(kind + " ends", 1.0 - before, CreatureSketch.colour(kind, key, 1), 1e-9);
			}
		}
	}

	@Test
	public void coloursNeverShowMoreThanTheSheetTheyAreOn()
	{
		for (CreatureSketch.Kind kind : CreatureSketch.Kind.values())
			for (float key : KEYS)
				for (double p = 0; p <= 1.0; p += 0.01)
					assertTrue(kind + " " + key + " " + p, CreatureSketch.colour(kind, key, p)
						<= CreatureSketch.sheet(kind, key, p) + 1e-9);
	}

	@Test
	public void aCreatureIsPaperBeforeItIsColoured()
	{
		short[] colors = {OWN, OWN, OWN};
		byte[] clear = new byte[3];
		sketch(CreatureSketch.Kind.APPEAR).paint(colors, clear, null, 0.4);
		assertArrayEquals(new short[] {PAPER, PAPER, PAPER}, colors);
		assertArrayEquals(new byte[3], clear);
	}

	@Test
	public void nothingShowsBeforeTheDrawingAndNothingChangesAfterIt()
	{
		short[] colors = {OWN, OWN, OWN};
		byte[] clear = {0, 100, 0};
		CreatureSketch sketch = sketch(CreatureSketch.Kind.APPEAR);
		sketch.paint(colors, clear, null, 1.0);
		assertArrayEquals(new short[] {OWN, OWN, OWN}, colors);
		assertArrayEquals(new byte[] {0, 100, 0}, clear);
		sketch.paint(colors, clear, null, 0.0);
		assertArrayEquals(new byte[] {-1, -1, -1}, clear);
	}

	@Test
	public void aTexturedFaceLosesItsTextureOnlyWhileItIsPaper()
	{
		short[] textures = {7, 7, 7};
		sketch(CreatureSketch.Kind.APPEAR).paint(new short[] {OWN, OWN, OWN}, new byte[3], textures, 0.4);
		assertArrayEquals(new short[] {-1, -1, -1}, textures);
		short[] whole = {7, 7, 7};
		sketch(CreatureSketch.Kind.APPEAR).paint(new short[] {OWN, OWN, OWN}, new byte[3], whole, 1.0);
		assertArrayEquals(new short[] {7, 7, 7}, whole);
	}

	@Test
	public void aShadowNeverTurnsToPaper()
	{
		short[] colors = {OWN, 3, OWN};
		byte[] clear = new byte[3];
		sketch(CreatureSketch.Kind.APPEAR, false, true, false).paint(colors, clear, null, 0.4);
		assertEquals(3, colors[1]);
		assertEquals("unseen until the colours come", -1, clear[1]);
	}

	@Test
	public void onlyFlatDarkFacesOnTheGroundAreShadow()
	{
		float[] y = {0, 0, 0, -50};
		int[][] corners = {{0, 0, 0}, {1, 1, 1}, {2, 2, 3}};
		boolean[] shadow = CreatureSketch.shadows(y, corners, 3, new short[] {3, 100, 3}, null);
		assertTrue(shadow[0]);
		assertFalse("a light face on the ground", shadow[1]);
		assertFalse("a dark face that rises", shadow[2]);
	}
}
