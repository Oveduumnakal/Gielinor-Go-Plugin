/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** Checks how a creature's origin is written down and put into words. */
public class OriginTest
{
	@Test
	public void anOriginIsWordedByWhereItCameFrom()
	{
		assertEquals("Caught in Lumbridge", Origin.text(Origin.caught("Lumbridge")));
		assertEquals("Hatched in Varrock", Origin.text(Origin.hatched("Varrock")));
		assertEquals("Gift from the Wise Old Man", Origin.text(Origin.GIFT));
	}

	@Test
	public void noAreaOrAnUnknownTextGivesNoWords()
	{
		assertNull(Origin.caught(null));
		assertNull(Origin.hatched(""));
		assertNull(Origin.text(null));
		assertNull(Origin.text("caught:"));
		assertNull(Origin.text("somewhere:else"));
	}
}
