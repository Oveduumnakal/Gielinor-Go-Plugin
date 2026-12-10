/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** Checks that the battle controls open clear of the pinned boxes. */
public class ControlsPlaceTest
{
	private static final Dimension SIZE = new Dimension(200, 150);

	@Test
	public void withNothingInTheWayTheyOpenTopLeft()
	{
		assertEquals(new Point(ControlsPlace.FIRST_X, ControlsPlace.FIRST_Y),
			ControlsPlace.first(SIZE, Collections.emptyList()));
		assertEquals(new Point(ControlsPlace.FIRST_X, ControlsPlace.FIRST_Y),
			ControlsPlace.first(SIZE, Collections.singletonList(new Rectangle())));
	}

	@Test
	public void theyStepRightOfEveryBoxInTheWay()
	{
		Rectangle party = new Rectangle(5, 20, 150, 120);
		Rectangle tracker = new Rectangle(160, 20, 100, 60);

		assertEquals(new Point(260 + ControlsPlace.GAP, ControlsPlace.FIRST_Y),
			ControlsPlace.first(SIZE, Arrays.asList(tracker, party)));
	}

	@Test
	public void aBoxFurtherDownDoesNotMoveThem()
	{
		Rectangle low = new Rectangle(5, 400, 150, 120);

		assertEquals(new Point(ControlsPlace.FIRST_X, ControlsPlace.FIRST_Y),
			ControlsPlace.first(SIZE, Collections.singletonList(low)));
	}
}
