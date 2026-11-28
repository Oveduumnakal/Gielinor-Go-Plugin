/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** Checks which models the intro's speakers use. */
public class SpeakerPortraitsTest
{
	@Test
	public void theSpeakersAreTheWiseOldManAndTheManSpecies()
	{
		assertEquals(2108, SpeakerPortraits.npcId(IntroScript.Speaker.WOM));
		assertEquals(3106, SpeakerPortraits.npcId(IntroScript.Speaker.MAN));
	}
}
