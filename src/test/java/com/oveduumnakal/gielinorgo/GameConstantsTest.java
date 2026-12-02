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
 * Pins the game ids the plugin reads to the numbers they have today. The weekly "Game update check" builds against the
 * newest RuneLite release, so when a game update moves the bank or chat box to another interface component, or
 * renumbers an animation the catch scene plays, this test fails and says which one, instead of the plugin quietly
 * watching the wrong widget or playing the wrong animation. Only ids the plugin's own code reads are pinned here.
 */
public class GameConstantsTest
{
	private static int component(int group, int child)
	{
		return (group << 16) | child;
	}

	@Test
	public void bankWidgetIsStillTheSameComponent()
	{
		assertEquals("the bank component moved: BankWatch.bankOpen reads the wrong widget", component(12, 1),
			InterfaceID.Bankmain.UNIVERSE);
	}

	@Test
	public void chatboxWidgetIsStillTheSameComponent()
	{
		assertEquals("the chat box component moved: chatboxFocused reads the wrong widget", component(162, 0),
			InterfaceID.Chatbox.UNIVERSE);
	}

	@Test
	public void catchThrowIsStillTheSameSequence()
	{
		assertEquals("HUMAN_THROW (the player's catch throw)", 385, AnimationID.HUMAN_THROW);
	}

	@Test
	public void catchReactionsMatchTheGamesEmotes()
	{
		assertEquals("CatchScene.CHEER no longer matches EMOTE_CHEER", AnimationID.EMOTE_CHEER, CatchScene.CHEER);
		assertEquals("CatchScene.ANGRY no longer matches EMOTE_ANGRY", AnimationID.EMOTE_ANGRY, CatchScene.ANGRY);
		assertEquals("CatchScene.CRY no longer matches EMOTE_CRY", AnimationID.EMOTE_CRY, CatchScene.CRY);
	}

	@Test
	public void introSpeakersStillPlayTheSameAnimations()
	{
		assertEquals("HUMAN_READY (a speaker's standing loop)", 808, AnimationID.HUMAN_READY);
		assertEquals("EMOTE_WAVE", AnimationID.EMOTE_WAVE, SpeakerPortraits.animation(IntroScript.Emote.WAVE));
		assertEquals("EMOTE_BOW", AnimationID.EMOTE_BOW, SpeakerPortraits.animation(IntroScript.Emote.BOW));
		assertEquals("EMOTE_SHRUG", AnimationID.EMOTE_SHRUG, SpeakerPortraits.animation(IntroScript.Emote.SHRUG));
		assertEquals("EMOTE_PANIC", AnimationID.EMOTE_PANIC, SpeakerPortraits.animation(IntroScript.Emote.PANIC));
		assertEquals("EMOTE_CRY", AnimationID.EMOTE_CRY, SpeakerPortraits.animation(IntroScript.Emote.CRY));
	}
}
