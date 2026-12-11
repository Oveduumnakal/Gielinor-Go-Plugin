/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

/** The pin button's pictures, how solid they are drawn and the wiggle. */
public class PinButtonTest
{
	private static final double EXACT = 1e-9;

	@Test
	public void bothPinsHaveAPictureAtTheSizeTheButtonUses()
	{
		assertNotNull(PinIcons.source(true, 22));
		assertNotNull(PinIcons.source(false, 22));
	}

	@Test
	public void aPinNewlyUnderThePointerWigglesOnceThenRests()
	{
		assertEquals(0, PinButton.wiggle(MotionMode.FULL, 0), EXACT);
		assertNotEquals(0, PinButton.wiggle(MotionMode.FULL, 60), 0.05);
		assertEquals(0, PinButton.wiggle(MotionMode.FULL, 500), EXACT);
		assertEquals(0, PinButton.wiggle(MotionMode.FULL, 5_000), EXACT);
	}

	@Test
	public void nothingWigglesWhenAnimationsAreReducedOrOff()
	{
		assertEquals(0, PinButton.wiggle(MotionMode.REDUCED, 60), EXACT);
		assertEquals(0, PinButton.wiggle(MotionMode.OFF, 60), EXACT);
	}

	@Test
	public void aPinIsSolidWhenPinnedHalfWhenNotAndFaintWhenItCannotBePressed()
	{
		assertEquals(1.0, PinButton.opacity(MotionMode.FULL, true, true, false, 0), EXACT);
		assertEquals(0.5, PinButton.opacity(MotionMode.FULL, false, true, false, 0), EXACT);
		assertEquals(0.35, PinButton.opacity(MotionMode.FULL, false, false, false, 0), EXACT);
	}

	@Test
	public void anUnpinnedPinBrightensUnderThePointer()
	{
		assertEquals(0.85, PinButton.opacity(MotionMode.FULL, false, true, true, 1_000), EXACT);
		assertEquals(0.85, PinButton.opacity(MotionMode.OFF, false, true, true, 0), EXACT);
	}
}
