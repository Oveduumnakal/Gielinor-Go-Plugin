/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** Checks which models and animations the intro's speakers use. */
public class SpeakerPortraitsTest
{
	@Test
	public void theSpeakersAreTheWiseOldManAndTheManSpecies()
	{
		assertEquals(2108, SpeakerPortraits.npcId(IntroScript.Speaker.WOM));
		assertEquals(3106, SpeakerPortraits.npcId(IntroScript.Speaker.MAN));
	}

	@Test
	public void aTalkingHeadPlaysTheFaceAndAStandingSpeakerJustStands()
	{
		SpeakerPortraits.Style head = SpeakerPortraits.Style.CHATHEAD;

		assertEquals(588, SpeakerPortraits.animation(IntroScript.Face.NEUTRAL, head));
		assertEquals(567, SpeakerPortraits.animation(IntroScript.Face.HAPPY, head));
		assertEquals(571, SpeakerPortraits.animation(IntroScript.Face.SHOCK, head));
		assertEquals(596, SpeakerPortraits.animation(IntroScript.Face.SCARED, head));
		assertEquals(610, SpeakerPortraits.animation(IntroScript.Face.SAD, head));
		for (IntroScript.Face face : IntroScript.Face.values())
			assertEquals(808, SpeakerPortraits.animation(face, SpeakerPortraits.Style.STANDING));
	}
}
