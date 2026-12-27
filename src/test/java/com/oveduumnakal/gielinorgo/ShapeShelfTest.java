/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The shapes that are kept for the crystal creatures: only the last few, and any other can be had again. */
public class ShapeShelfTest
{
	private static PortraitPainter.Mesh shape()
	{
		return new PortraitPainter.Mesh(new float[3], new float[3], new float[3], new int[3][1], new int[3][1], null);
	}

	@Test
	public void onlyTheLastShapesAreKept()
	{
		ShapeShelf shelf = new ShapeShelf();
		for (int i = 0; i < ShapeShelf.KEPT; i++)
			shelf.put("creature " + i, shape());

		assertNotNull("looked at again", shelf.get("creature 0"));
		for (int i = 0; i < 5; i++)
			shelf.put("other " + i, shape());

		assertEquals(ShapeShelf.KEPT, shelf.size());
		assertNotNull(shelf.get("creature 0"));
		assertNull(shelf.get("creature 1"));
	}

	@Test
	public void aShapeThatIsGoneIsAskedForOnceUntilItIsAnswered()
	{
		ShapeShelf shelf = new ShapeShelf();
		assertTrue(shelf.miss("imp"));
		assertFalse(shelf.miss("imp"));
		shelf.unanswered("imp");
		assertTrue("the model was not there, so again", shelf.miss("imp"));

		shelf.put("imp", shape());
		assertFalse("it is here", shelf.miss("imp"));
	}
}
