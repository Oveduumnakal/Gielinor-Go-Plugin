/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The beats of the intro's battle demo, and which of its two panels is in colour. */
public class BattleDemoTest
{
	private static BattleDemo.Frame at(boolean turnBased, int beat, double through)
	{
		return BattleDemo.at(turnBased, (long) ((beat + through) * BattleDemo.BEAT_MS));
	}

	@Test
	public void bothTypesGoThroughTheSameBeatsAndStartAgain()
	{
		for (boolean turnBased : new boolean[] {false, true})
		{
			for (int beat = 0; beat < BattleDemo.BEATS; beat++)
				assertEquals(beat, at(turnBased, beat, 0.5).beat);

			assertEquals(0, at(turnBased, BattleDemo.BEATS, 0.0).beat);
			assertEquals(BattleDemo.Press.BATTLE, at(turnBased, 0, 0.2).press);
			assertEquals(BattleDemo.Press.HEAL, at(turnBased, 1, 0.2).press);
			assertEquals(BattleDemo.Press.JAR, at(turnBased, 3, 0.2).press);
			assertEquals(1.0, at(turnBased, 3, 0.9).jar, 0.0);
		}
	}

	@Test
	public void onlyATurnBasedBattleHasAnAttackToPress()
	{
		assertEquals(BattleDemo.Press.ATTACK, at(true, 2, 0.2).press);
		assertEquals(BattleDemo.Press.NONE, at(false, 2, 0.2).press);
		assertTrue(at(false, 2, 0.9).foeDown);
	}

	@Test
	public void theColouredPanelFollowsThePointerAndThenTheSelection()
	{
		assertEquals(0, BattleDemo.lit(null, false));
		assertEquals(1, BattleDemo.lit(null, true));
		assertEquals(1, BattleDemo.lit(IntroPage.optionId(1), false));
		assertEquals(0, BattleDemo.lit(IntroPage.optionId(0), true));
		assertEquals(1, BattleDemo.lit(IntroPage.ID_CONFIRM, true));
	}
}
