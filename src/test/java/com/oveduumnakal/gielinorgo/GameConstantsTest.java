/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;

import static org.junit.Assert.assertEquals;

/**
 * Pins the game ids the plugin reads from RuneLite's constants to the numbers they have today. The weekly
 * "Game update check" builds against the newest RuneLite release, so when a game update moves the bank or chat box to
 * another interface group, or renumbers a player animation the intro and the catch throw play, this test fails and
 * says which one, instead of the plugin quietly watching the wrong widget or playing the wrong animation.
 */
public class GameConstantsTest
{
	/** The group of an interface is the upper half of a component id. */
	private static int group(int component)
	{
		return component >>> 16;
	}

	@Test
	public void bankWidgetIsStillInterfaceGroup12()
	{
		assertEquals("the bank interface group moved: BankWatch.bankOpen reads the wrong widget", 12,
			group(InterfaceID.Bankmain.UNIVERSE));
	}

	@Test
	public void chatboxWidgetIsStillInterfaceGroup162()
	{
		assertEquals("the chat box interface group moved: chatboxFocused reads the wrong widget", 162,
			group(InterfaceID.Chatbox.UNIVERSE));
	}

	@Test
	public void playerAnimationsAreStillTheSameSequences()
	{
		assertEquals("HUMAN_READY (the standing pose every speaker is framed by)", 808, AnimationID.HUMAN_READY);
		assertEquals("HUMAN_THROW (the player's catch throw)", 385, AnimationID.HUMAN_THROW);
	}

	@Test
	public void emoteAnimationsAreStillTheSameSequences()
	{
		assertEquals("EMOTE_YES", 855, AnimationID.EMOTE_YES);
		assertEquals("EMOTE_BOW", 858, AnimationID.EMOTE_BOW);
		assertEquals("EMOTE_LAUGH", 861, AnimationID.EMOTE_LAUGH);
		assertEquals("EMOTE_CHEER", 862, AnimationID.EMOTE_CHEER);
		assertEquals("EMOTE_WAVE", 863, AnimationID.EMOTE_WAVE);
		assertEquals("EMOTE_CLAP", 865, AnimationID.EMOTE_CLAP);
		assertEquals("EMOTE_GLASS_BOX", 1131, AnimationID.EMOTE_GLASS_BOX);
		assertEquals("EMOTE_PANIC", 2105, AnimationID.EMOTE_PANIC);
		assertEquals("EMOTE_SHRUG", 2113, AnimationID.EMOTE_SHRUG);
	}
}
