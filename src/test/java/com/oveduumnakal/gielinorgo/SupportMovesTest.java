/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Checks the moves that deal no damage (issue 520): what they do, when they fail, how long they last, auto play. */
public class SupportMovesTest
{
	private static final Species FIGHTER = new Species("Fighter", 20, CombatType.STAB);
	private static final Species DUMMY = new Species("Dummy", 20, CombatType.STAB);
	private static final Species SPIDER = new Species("Spider", 20, CombatType.STAB, Trait.POISONOUS);
	private static final Move WEAK = new Move("weak", "Weak", CombatType.STAB, 1.0, 1.0);
	private static final Move BIG = new Move("big", "Big", CombatType.STAB, 2.0, 1.0);

	private static final Move MEND = support("mend", "Mend", Support.of(Support.Kind.HEAL, 0).healing(0.3, 2));
	private static final Move FOCUS = support("focus", "Focus",
		Support.of(Support.Kind.RAISE, 3).changing(0.25, 0, 0, 0));
	private static final Move QUICKEN = support("quicken", "Quicken",
		Support.of(Support.Kind.RAISE, 3).changing(0, 0, 0.5, 0));
	private static final Move INTIMIDATE = support("intimidate", "Intimidate",
		Support.of(Support.Kind.LOWER, 3).changing(-0.2, 0, 0, 0));
	private static final Move WEAKEN = support("weaken", "Weaken",
		Support.of(Support.Kind.LOWER, 4).changing(-0.2, 0, 0, 0));
	private static final Move PRAY_MELEE = support("protect_melee", "Protect from Melee",
		Support.of(Support.Kind.PRAY, 2).guarding(Support.Guard.MELEE));
	private static final Move PRAY_MAGIC = support("protect_magic", "Protect from Magic",
		Support.of(Support.Kind.PRAY, 2).guarding(Support.Guard.MAGIC));
	private static final Move TOXIC = support("toxic_spit", "Toxic spit",
		Support.of(Support.Kind.AFFLICT, 0).afflicting("POISON"));
	private static final Move TAUNT = support("taunt", "Taunt", Support.of(Support.Kind.TAUNT, 2));
	private static final Move PURIFY = support("purify", "Purify", Support.of(Support.Kind.PURIFY, 3));
	private static final Move LEECH = support("soul_leech", "Soul leech",
		Support.of(Support.Kind.REGEN, 5).healing(1.0 / 12.0, 0));

	private static Move support(String id, String name, Support what)
	{
		return new Move(id, name, CombatType.MAGIC, 0, 1.0).withSupport(what);
	}

	private static Combatant fighter(int level, double health, Move... moves)
	{
		return new Combatant(FIGHTER, "Fighter", level, health).moves(Arrays.asList(moves));
	}

	private static Combatant dummy(int level, Move... moves)
	{
		Combatant made = new Combatant(DUMMY, "Dummy", level, 1.0);
		return moves.length == 0 ? made : made.moves(Arrays.asList(moves));
	}

	private static BattleState duel(Combatant mine, Combatant foe)
	{
		return new BattleState(Collections.singletonList(mine), Collections.singletonList(foe), new Random(3),
			BattleState.Mode.SINGLE);
	}

	private static String text(TurnResult turn)
	{
		List<String> out = new ArrayList<>();
		for (BattleLine line : turn.lines())
			out.add(line.text());

		return String.join(" | ", out);
	}

	private static BattleLine.Kind firstKind(TurnResult turn)
	{
		List<BattleLine> hits = turn.hits();
		return hits.get(0).kind();
	}

	@Test
	public void aHealWorksTwiceAndThenFailsWastingTheTurn()
	{
		Combatant mine = fighter(40, 0.2, WEAK, MEND);
		BattleState state = duel(mine, dummy(3, WEAK));

		String first = text(state.step(BattleChoice.attack(1)));
		assertTrue(first, first.contains("Fighter uses Mend: +"));
		assertEquals(1, mine.effects().usesLeft(MEND));

		state.step(BattleChoice.attack(1));
		assertEquals(0, mine.effects().usesLeft(MEND));

		mine.hit(5);
		double before = mine.hp();
		String third = text(state.step(BattleChoice.attack(1)));
		assertTrue(third, third.contains("Fighter uses Mend, but Fighter has no Mend left"));
		assertTrue("the failed heal healed nothing", mine.hp() <= before);
	}

	@Test
	public void usingAnEffectThatIsOnFailsAndDoesNotRestartIt()
	{
		Combatant mine = fighter(30, 1.0, WEAK, FOCUS);
		BattleState state = duel(mine, dummy(30, WEAK));

		assertTrue(text(state.step(BattleChoice.attack(1))).contains("Fighter uses Focus: attack up"));
		String again = text(state.step(BattleChoice.attack(1)));
		assertTrue(again, again.contains("Fighter uses Focus, but it is already on"));
		assertEquals("ATK+", mine.effects().tags());

		String third = text(state.step(BattleChoice.attack(0)));
		assertFalse(third, third.contains("wore off"));
		String fourth = text(state.step(BattleChoice.attack(0)));
		assertTrue("three rounds after the round it was used: " + fourth, fourth.contains("Fighter's Focus wore off"));
		assertFalse(mine.effects().any());
	}

	@Test
	public void raisesAndLoweringsChangeTheDamage()
	{
		Combatant attacker = fighter(40, 1.0, WEAK);
		Combatant defender = dummy(40);
		int plain = BattleSim.damage(attacker, WEAK, defender, new Random(5));

		attacker.effects().add(FOCUS);
		int focused = BattleSim.damage(attacker, WEAK, defender, new Random(5));
		attacker.effects().add(INTIMIDATE);
		int both = BattleSim.damage(attacker, WEAK, defender, new Random(5));

		assertTrue(plain + " < " + focused, focused > plain);
		assertTrue(both + " < " + focused, both < focused);
		assertEquals(1.25 * 0.8, attacker.effects().attackFactor(), 1e-9);
	}

	@Test
	public void aPrayerCutsItsOwnStyleBySixtyPercent()
	{
		Combatant attacker = fighter(60, 1.0, WEAK);
		Combatant defender = dummy(10);
		int open = BattleSim.damage(attacker, WEAK, defender, new Random(5));

		defender.effects().add(PRAY_MAGIC);
		assertEquals("magic prayer lets a stab through", open, BattleSim.damage(attacker, WEAK, defender,
			new Random(5)));

		defender.effects().add(PRAY_MELEE);
		int prayed = BattleSim.damage(attacker, WEAK, defender, new Random(5));
		assertEquals(open * 0.4, prayed, 1.0);
		assertEquals("a new prayer takes the place of the old one", Support.Guard.MELEE, defender.effects().prayer());
	}

	@Test
	public void theSameLoweringFromAnotherMoveFails()
	{
		Combatant mine = fighter(20, 1.0, WEAK);
		Combatant foe = dummy(20);
		foe.effects().add(INTIMIDATE);

		assertEquals("Dummy is already affected", SupportRules.failure(mine, foe, WEAKEN));
		assertNull(SupportRules.failure(mine, foe, TAUNT));
	}

	@Test
	public void aStatusMoveFailsOnAFoeWithAStatusOrImmune()
	{
		Combatant mine = fighter(20, 1.0, WEAK);
		Combatant stunned = dummy(20);
		assertTrue(stunned.afflict(Status.STUN, new Random(1)));
		Combatant spider = new Combatant(SPIDER, "Spider", 20, 1.0);

		assertEquals("Dummy already has a status", SupportRules.failure(mine, stunned, TOXIC));
		assertEquals("Spider cannot be poisoned", SupportRules.failure(mine, spider, TOXIC));
		assertNull(SupportRules.failure(mine, dummy(20), TOXIC));
	}

	@Test
	public void aStatusMovePutsItsStatusOn()
	{
		Combatant mine = fighter(30, 1.0, WEAK, TOXIC);
		Combatant foe = dummy(30, WEAK);
		String turn = text(duel(mine, foe).step(BattleChoice.attack(1)));

		assertTrue(turn, turn.contains("Fighter uses Toxic spit"));
		assertTrue(turn, turn.contains("Dummy is poisoned!"));
	}

	@Test
	public void aTauntedFoeUsesOnlyAPlainAttack()
	{
		Combatant mine = fighter(40, 1.0, WEAK, TAUNT);
		Combatant foe = dummy(20, BIG);
		BattleState state = duel(mine, foe);

		String taunted = text(state.step(BattleChoice.attack(1)));
		assertTrue(taunted, taunted.contains("Dummy is taunted"));
		String next = text(state.step(BattleChoice.attack(0)));
		assertTrue(next, next.contains("Dummy is taunted and can only attack"));
		assertFalse(next, next.contains("Dummy uses Big"));
	}

	@Test
	public void purifyCuresAndKeepsNewStatusesOff()
	{
		Combatant mine = fighter(40, 1.0, WEAK, PURIFY);
		assertTrue(mine.afflict(Status.POISON, new Random(1)));
		String turn = text(duel(mine, dummy(3, WEAK)).step(BattleChoice.attack(1)));

		assertTrue(turn, turn.contains("Fighter uses Purify: cured of poison"));
		assertNull(mine.status());
		assertFalse(mine.canAfflict(Status.BURN));
	}

	@Test
	public void soulLeechHealsAtTheEndOfFiveRounds()
	{
		Combatant mine = fighter(40, 0.3, LEECH, FOCUS);
		BattleState state = duel(mine, dummy(3, WEAK));
		int drains = 0;
		for (int round = 0; round < 7; round++)
		{
			String turn = text(state.step(BattleChoice.attack(round == 0 ? 0 : 1)));
			drains += turn.contains("Fighter drains life +") ? 1 : 0;
			if (state.ended() != null)
				break;
		}

		assertEquals(5, drains);
	}

	@Test
	public void quickenLetsTheSlowerCreatureGoFirstNextRound()
	{
		Combatant mine = fighter(20, 1.0, WEAK, QUICKEN);
		Combatant foe = dummy(26, WEAK);
		BattleState state = duel(mine, foe);

		TurnResult first = state.step(BattleChoice.attack(1));
		assertEquals("the faster foe goes first", BattleLine.Kind.FOE_HIT, firstKind(first));
		TurnResult second = state.step(BattleChoice.attack(0));
		assertEquals("quickened, the player's creature goes first", BattleLine.Kind.LEAD_HIT, firstKind(second));
	}

	@Test
	public void switchingOutEndsTheEffectsButKeepsHealUses()
	{
		Combatant first = fighter(30, 0.5, WEAK, FOCUS, MEND);
		Combatant second = fighter(30, 1.0, WEAK);
		BattleState state = new BattleState(Arrays.asList(first, second), Collections.singletonList(dummy(3, WEAK)),
			new Random(3), BattleState.Mode.CHAMPION);
		state.step(BattleChoice.attack(1));
		state.step(BattleChoice.attack(2));
		assertTrue(first.effects().any());

		state.step(BattleChoice.switchTo(1));

		assertFalse(first.effects().any());
		assertEquals(1, first.effects().usesLeft(MEND));
	}

	@Test
	public void autoPlayHealsWhenLowAndAttacksWhenItCanWin()
	{
		Combatant low = fighter(40, 0.2, WEAK, MEND);
		assertSame(MEND, SupportRules.autoPick(low, dummy(20, WEAK), low.moves()));

		Combatant healthy = fighter(40, 1.0, WEAK, MEND);
		assertNull("no heal at full health", SupportRules.autoPick(healthy, dummy(20, WEAK), healthy.moves()));

		Combatant nearlyDown = dummy(20, WEAK);
		nearlyDown.hit(nearlyDown.maxHp() - 1);
		assertNull("it finishes the foe instead", SupportRules.autoPick(low, nearlyDown, low.moves()));
	}

	@Test
	public void autoPlayRaisesOnceOnItsFirstTurnAndNeverPicksAFailingMove()
	{
		Combatant mine = fighter(30, 1.0, WEAK, FOCUS);
		Combatant foe = dummy(30, WEAK);
		assertSame(FOCUS, SupportRules.autoPick(mine, foe, mine.moves()));

		mine.effects().add(FOCUS);
		assertNull("Focus is on", SupportRules.autoPick(mine, foe, mine.moves()));

		mine.effects().clear();
		mine.effects().act();
		assertNull("not on its first turn", SupportRules.autoPick(mine, foe, mine.moves()));
	}

	@Test
	public void autoPlayPraysAgainstTheFoesStrongestStyle()
	{
		Combatant mine = fighter(30, 1.0, WEAK, PRAY_MAGIC, PRAY_MELEE);
		Combatant foe = dummy(30, BIG);
		assertSame(PRAY_MELEE, SupportRules.autoPick(mine, foe, mine.moves()));
	}

	@Test
	public void anAutomaticBattleWithSupportMovesStillEnds()
	{
		for (int seed = 0; seed < 40; seed++)
		{
			Combatant mine = fighter(30, 1.0, WEAK, FOCUS, MEND, PRAY_MELEE);
			Combatant foe = dummy(30, WEAK, INTIMIDATE, LEECH, TAUNT);
			BattleResult result = BattleSim.fight(mine, foe, new Random(seed));
			assertNotNull(result);
		}
	}

	@Test
	public void theEliteRunSharesHealUsesAcrossItsBattles()
	{
		EliteRun run = new EliteRun(null, null);
		Creature creature = new Creature("goblin", 5, 0L);
		Map<String, Integer> tally = run.healsUsed(creature);
		assertSame(tally, run.healsUsed(creature));

		Combatant firstBattle = fighter(30, 0.3, WEAK, MEND);
		firstBattle.effects().shareUses(tally);
		firstBattle.effects().spend(MEND);
		firstBattle.effects().spend(MEND);

		Combatant nextBattle = fighter(30, 0.3, WEAK, MEND);
		nextBattle.effects().shareUses(run.healsUsed(creature));
		assertEquals(0, nextBattle.effects().usesLeft(MEND));
		Combatant otherBattle = fighter(30, 0.3, WEAK, MEND);
		assertEquals(2, otherBattle.effects().usesLeft(MEND));
		assertTrue(run.healsUsed(new Creature("goblin", 5, 0L)).isEmpty());
	}

	@Test
	public void aStartingMoveSetHasAtMostTwoSupportMoves()
	{
		Move bolt = new Move("bolt", "Bolt", CombatType.MAGIC, 1.0, 1.0);
		Move blast = new Move("blast", "Blast", CombatType.MAGIC, 1.5, 0.9);
		List<Move> kept = keep(Arrays.asList(bolt, FOCUS, MEND, blast, TAUNT, PURIFY));
		int supports = 0;
		for (Move move : kept)
			supports += move.damaging() ? 0 : 1;

		assertEquals(4, kept.size());
		assertEquals(2, supports);
		assertTrue(kept.contains(bolt) && kept.contains(blast));
	}

	/** Runs {@link MoveTable#movesAt}'s rule on a list of moves learned in order, through a table made in code. */
	private static List<Move> keep(List<Move> learned)
	{
		StringBuilder json = new StringBuilder("{\"moves\": [");
		StringBuilder learns = new StringBuilder();
		for (int i = 0; i < learned.size(); i++)
		{
			Move move = learned.get(i);
			Support what = move.support();
			json.append(i == 0 ? "" : ",").append("{\"id\": \"").append(move.id()).append("\", \"name\": \"")
				.append(move.name()).append("\", \"style\": \"MAGIC\", \"power\": ").append(what == null ? 1.0 : 0)
				.append(", \"accuracy\": 1.0").append(what == null ? "" : ", \"support\": {\"kind\": \"" + what.kind()
				+ "\", \"turns\": 2}").append("}");
			learns.append(i == 0 ? "" : ",").append("[\"").append(move.id()).append("\", ").append(i + 1).append("]");
		}

		json.append("], \"defaults\": {\"MAGIC\": \"p\"}, \"pools\": {\"p\": {\"styles\": [\"MAGIC\"], \"learns\": [")
			.append(learns).append("]}}, \"species\": {}}");
		MoveTable table = MoveTable.load(new Gson(), new StringReader(json.toString()));
		List<Move> kept = table.movesAt(new Species("Wizard", 20, CombatType.MAGIC), 99);
		List<Move> mapped = new ArrayList<>();
		for (Move move : kept)
		{
			for (Move original : learned)
			{
				if (original.id().equals(move.id()))
					mapped.add(original);
			}
		}

		return mapped;
	}
}
