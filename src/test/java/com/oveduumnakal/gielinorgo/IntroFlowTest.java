/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Steps through the intro: the typewriter, Back, Skip, the two choices and the starter pick. */
public class IntroFlowTest
{
	private static final long LATER = 60_000L;

	private final IntroScript script = IntroScript.load(new Gson());

	private IntroFlow flow(boolean replay)
	{
		return new IntroFlow(script, replay, false, WindowLook.RUNELITE_DARK, WindowAnimation.SHARD, 0L);
	}

	/** The intro with the look confirmed, on the first line that is only said. */
	private IntroFlow talking(long nowMs)
	{
		IntroFlow flow = flow(false);
		assertEquals(IntroScript.Kind.LOOK, flow.confirm(nowMs));
		return flow;
	}

	/** Reads on until the line asks for something, and returns what it asks for. */
	private static IntroScript.Kind readOn(IntroFlow flow)
	{
		while (flow.line().kind() == IntroScript.Kind.TALK || flow.line().kind() == IntroScript.Kind.OPEN_JAR)
		{
			if (flow.openJar(LATER) == IntroFlow.Step.NOTHING
				&& flow.advance(LATER, false) != IntroFlow.Step.MOVED)
				break;
		}

		return flow.line().kind();
	}

	@Test
	public void theTypewriterShowsFortyCharactersASecondAndAClickShowsTheRest()
	{
		IntroFlow flow = talking(0L);

		assertEquals(0, flow.shownChars(0L, true));
		assertEquals(20, flow.shownChars(500L, true));
		assertFalse(flow.typed(500L, true));

		assertEquals(IntroFlow.Step.TYPED, flow.advance(500L, true));
		assertTrue(flow.typed(500L, true));
		assertEquals(IntroFlow.Step.MOVED, flow.advance(500L, true));
		assertEquals(0, flow.shownChars(500L, true));
	}

	@Test
	public void withoutTheTypewriterAWholeLineShowsAtOnce()
	{
		IntroFlow flow = talking(0L);

		assertTrue(flow.typed(0L, false));
		assertEquals(IntroFlow.Step.MOVED, flow.advance(0L, false));
	}

	@Test
	public void backGoesALineAndStopsAtTheFirst()
	{
		IntroFlow flow = flow(false);
		assertEquals(IntroFlow.Step.NOTHING, flow.back(0L));
		String first = flow.line().text();
		flow.confirm(0L);

		assertEquals(IntroFlow.Step.MOVED, flow.back(0L));
		assertEquals(first, flow.line().text());
	}

	@Test
	public void theJarLineWaitsForTheJar()
	{
		IntroFlow flow = talking(0L);
		assertEquals(IntroFlow.Step.NOTHING, flow.openJar(0L));
		flow.advance(0L, false);

		assertEquals(IntroScript.Kind.OPEN_JAR, flow.line().kind());
		assertEquals(IntroFlow.Step.NOTHING, flow.advance(0L, false));
		assertEquals(IntroFlow.Step.MOVED, flow.openJar(0L));
		assertFalse("the Man is out and talking", flow.line()
			.remarks()
			.isEmpty());
	}

	@Test
	public void aHeldLineStartsItsWordsLater()
	{
		IntroFlow flow = flow(false);
		flow.hold(1_000L);

		assertEquals(0, flow.shownChars(900L, true));
		assertEquals(20, flow.shownChars(1_500L, true));
	}

	@Test
	public void theWordsWaitForTheManToGetOutOfTheJarAndHaveHisSay()
	{
		IntroFlow flow = talking(0L);
		flow.advance(0L, false);
		flow.openJar(5_000L);
		long starts = 5_000L + IntroStage.SHAKE_MS + IntroStage.POP_MS + IntroFlow.REPLY_MS;

		assertEquals(starts, flow.since());
		assertEquals(0, flow.shownChars(starts, true));
		assertEquals("one click on is the next line, with none for the Man", IntroFlow.Step.TYPED,
			flow.advance(5_000L, true));
		assertEquals(IntroFlow.Step.MOVED, flow.advance(5_000L, true));
		assertEquals(5_000L + IntroFlow.REPLY_MS, flow.since());
	}

	@Test
	public void aStarterCardCanOnlyBePickedOnItsLine()
	{
		IntroFlow flow = flow(false);
		flow.chooseStarter(2);
		assertEquals(-1, flow.starter());

		flow.skip(0L);
		flow.chooseStarter(2);

		assertEquals(2, flow.starter());
	}

	@Test
	public void aChoiceWaitsForConfirmAndIsHandedBackThen()
	{
		IntroFlow flow = flow(false);
		assertEquals("the look comes before anything is said", IntroScript.Kind.LOOK, readOn(flow));
		assertEquals(IntroFlow.Step.NOTHING, flow.advance(LATER, false));

		assertEquals("the setting in use is preselected", WindowAnimation.SHARD, flow.animation());
		flow.chooseTurnBased(true);
		assertFalse("only the choice on screen can be made", flow.turnBased());
		flow.chooseTheme(WindowLook.GLASS_SILVER);
		flow.chooseAnimation(WindowAnimation.SKETCH);
		assertEquals(IntroScript.Kind.LOOK, flow.confirm(LATER));
		assertEquals(WindowLook.GLASS_SILVER, flow.theme());
		assertEquals(WindowAnimation.SKETCH, flow.animation());
		assertNull("nothing to confirm on a plain line", flow.confirm(LATER));

		assertEquals(IntroScript.Kind.BATTLE_TYPE, readOn(flow));
		assertFalse("the setting in use is preselected", flow.turnBased());
		flow.chooseTheme(WindowLook.RUNELITE_DARK);
		assertEquals("the look is settled", WindowLook.GLASS_SILVER, flow.theme());
		flow.chooseTurnBased(true);
		assertEquals(IntroScript.Kind.BATTLE_TYPE, flow.confirm(LATER));
		assertTrue(flow.turnBased());
		assertNull("nothing to confirm on a plain line", flow.confirm(LATER));
	}

	@Test
	public void skipJumpsToTheStarterPickWhichCannotBeSkipped()
	{
		IntroFlow flow = flow(false);

		assertEquals(IntroFlow.Step.MOVED, flow.skip(0L));
		assertEquals(IntroScript.Kind.STARTER, flow.line().kind());
		assertFalse(flow.canSkip());
		assertEquals(IntroFlow.Step.NOTHING, flow.skip(0L));
		assertEquals(IntroFlow.Step.NOTHING, flow.advance(LATER, false));
	}

	@Test
	public void afterThePickTheSendOffPlaysAndBackStopsThere()
	{
		IntroFlow flow = flow(false);
		flow.skip(0L);

		assertEquals(IntroFlow.Step.MOVED, flow.starterPicked(0L));
		String rival = flow.line().text();
		assertTrue(rival.contains("Bryn"));
		assertEquals(IntroFlow.Step.NOTHING, flow.back(0L));

		assertEquals(IntroFlow.Step.MOVED, flow.advance(0L, false));
		assertEquals(IntroFlow.Step.MOVED, flow.back(0L));
		assertEquals(IntroFlow.Step.MOVED, flow.advance(0L, false));
		assertEquals(IntroFlow.Step.MOVED, flow.advance(0L, false));
		assertEquals(IntroFlow.Step.END, flow.advance(0L, false));
	}

	@Test
	public void skipAfterThePickEndsTheIntro()
	{
		IntroFlow flow = flow(false);
		flow.skip(0L);
		flow.starterPicked(0L);

		assertEquals(IntroFlow.Step.END, flow.skip(0L));
	}

	@Test
	public void aReplayHasFiveSectionsAndSkipEndsIt()
	{
		IntroFlow flow = flow(true);

		assertEquals(5, flow.sections());
		assertEquals(6, flow(false).sections());
		assertEquals(IntroFlow.Step.END, flow.skip(0L));
	}
}
