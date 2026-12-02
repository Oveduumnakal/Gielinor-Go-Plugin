/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Checks which models and animations the intro's speakers use. */
public class SpeakerPortraitsTest
{
	@Test
	public void theSpeakersAreTheWiseOldManTheManSpeciesAndTheRival()
	{
		assertEquals(2108, SpeakerPortraits.npcId(IntroScript.Speaker.WOM));
		assertEquals(3106, SpeakerPortraits.npcId(IntroScript.Speaker.MAN));
		assertEquals(3113, SpeakerPortraits.npcId(IntroScript.Speaker.BRYN));
	}

	@Test
	public void everyEmoteHasAnAnimationOfItsOwn()
	{
		Set<Integer> used = new HashSet<>();
		for (IntroScript.Emote emote : IntroScript.Emote.values())
			assertTrue(emote.name(), used.add(SpeakerPortraits.animation(emote)));

		assertEquals(808, SpeakerPortraits.animation(IntroScript.Emote.NONE));
		assertEquals(1131, SpeakerPortraits.animation(IntroScript.Emote.GLASS_BOX));
		assertEquals(860, SpeakerPortraits.animation(IntroScript.Emote.CRY));
	}
}
