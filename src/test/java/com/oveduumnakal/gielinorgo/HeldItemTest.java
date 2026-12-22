/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks what each held item does in a battle, and how items move between the Bag and creatures. */
public class HeldItemTest
{
	private static final Species CHICKEN = new Species("Chicken", 1, CombatType.STAB);
	private static final Species GOBLIN = new Species("Goblin", 2, CombatType.STAB);

	private final List<String> messages = new ArrayList<>();
	private GoGame game;
	private Creature goblin;

	@Before
	public void setUp()
	{
		SpeciesTable table = new SpeciesTable(Arrays.asList(CHICKEN, GOBLIN));
		game = new GoGame(table, new Random(11), () -> 1_000_000L, notice -> messages.add(notice.text()));
		goblin = new Creature("goblin", 20, 1L);
		game.data().team.add(goblin);
	}

	private static Combatant holding(HeldItem item, double health)
	{
		return new Combatant(GOBLIN, 30, health).holding(item);
	}

	@Test
	public void aStyleBoosterRaisesOnlyItsOwnStyle()
	{
		Combatant fighter = holding(HeldItem.WHETSTONE, 1.0);

		assertEquals(1.10, fighter.heldBoost(CombatType.SLASH), 1e-9);
		assertEquals(1.0, fighter.heldBoost(CombatType.STAB), 1e-9);
		assertEquals(1.0, holding(null, 1.0).heldBoost(CombatType.SLASH), 1e-9);
	}

	@Test
	public void theCharmStopsPoisonAndVenomOnly()
	{
		Combatant fighter = holding(HeldItem.ANTIPOISON_CHARM, 1.0);

		assertFalse(fighter.canAfflict(Status.POISON));
		assertFalse(fighter.canAfflict(Status.VENOM));
		assertTrue(fighter.canAfflict(Status.BURN));
	}

	@Test
	public void aCookedMealHealsOnlyAHurtCreature()
	{
		Combatant hurt = holding(HeldItem.COOKED_MEAL, 0.5);

		assertTrue(hurt.meal() > 0);
		assertTrue(hurt.hpFraction() > 0.5);
		assertEquals(0, holding(HeldItem.COOKED_MEAL, 1.0).meal());
	}

	@Test
	public void redberriesAreEatenOnceBelowHalf()
	{
		assertNull(holding(HeldItem.REDBERRIES, 0.8).eat());

		Combatant hurt = holding(HeldItem.REDBERRIES, 0.3);
		assertNotNull(hurt.eat());
		assertEquals(0.55, hurt.hpFraction(), 0.02);
		assertNull(hurt.eat());
		assertEquals(HeldItem.REDBERRIES, hurt.takeEaten());
		assertNull(hurt.takeEaten());
	}

	@Test
	public void cadavaAndDwellberriesRaiseAStatUntilTheCreatureLeaves()
	{
		Combatant attacker = holding(HeldItem.CADAVA_BERRIES, 0.3);
		double attack = attacker.attackNow();
		attacker.eat();
		assertEquals(attack * 1.25, attacker.attackNow(), 1e-9);
		attacker.leaveFight();
		assertEquals(attack, attacker.attackNow(), 1e-9);

		Combatant defender = holding(HeldItem.DWELLBERRIES, 0.3);
		double defence = defender.defenceNow();
		defender.eat();
		assertEquals(defence * 1.25, defender.defenceNow(), 1e-9);
	}

	@Test
	public void jangerberriesCureTheFirstStatus()
	{
		Combatant fighter = holding(HeldItem.JANGERBERRIES, 1.0);
		assertNull(fighter.eat());

		fighter.afflict(Status.POISON, new Random(1));
		assertNotNull(fighter.eat());
		assertNull(fighter.status());
	}

	@Test
	public void whiteBerriesLeaveOneHealthFromFull()
	{
		Combatant fighter = holding(HeldItem.WHITE_BERRIES, 1.0);

		fighter.hit(fighter.endure(10_000));
		assertEquals(1.0, fighter.hp(), 1e-9);

		Combatant hurt = holding(HeldItem.WHITE_BERRIES, 0.9);
		assertEquals(10_000, hurt.endure(10_000));
	}

	@Test
	public void poisonIvyBerriesPoisonTheFirstAttackerThatCanBePoisoned()
	{
		Combatant fighter = holding(HeldItem.POISON_IVY_BERRIES, 1.0);

		assertFalse(fighter.sting(holding(HeldItem.ANTIPOISON_CHARM, 1.0), new Random(1)));
		Combatant attacker = holding(null, 1.0);
		assertTrue(fighter.sting(attacker, new Random(1)));
		assertEquals(Status.POISON, attacker.status());
		assertFalse(fighter.sting(holding(null, 1.0), new Random(1)));
	}

	@Test
	public void anItemMovesBetweenTheBagAndACreature()
	{
		game.data().addHeld(HeldItem.WHETSTONE, 1);
		game.data().addHeld(HeldItem.RUNE_POUCH, 1);

		assertTrue(game.giveHeld(goblin, HeldItem.WHETSTONE));
		assertEquals("WHETSTONE", goblin.held);
		assertEquals(0, game.data().heldCount(HeldItem.WHETSTONE));
		assertFalse(game.giveHeld(goblin, HeldItem.WHETSTONE));

		assertTrue(game.giveHeld(goblin, HeldItem.RUNE_POUCH));
		assertEquals(1, game.data().heldCount(HeldItem.WHETSTONE));

		assertTrue(game.takeHeld(goblin));
		assertNull(goblin.held);
		assertEquals(1, game.data().heldCount(HeldItem.RUNE_POUCH));
		assertFalse(game.takeHeld(goblin));
	}

	@Test
	public void aCreatureThatIsTradedAwayLeavesItsItemBehind()
	{
		game.data().addHeld(HeldItem.COOKED_MEAL, 1);
		game.giveHeld(goblin, HeldItem.COOKED_MEAL);

		game.giveAway(goblin);

		assertEquals(1, game.data().heldCount(HeldItem.COOKED_MEAL));
		assertNull(goblin.held);
	}

	@Test
	public void aBerryEatenInABattleIsGoneAfterIt()
	{
		goblin.held = HeldItem.REDBERRIES.name();
		goblin.hpFraction = 0.45;
		goblin.hpStampMs = 1_000_000L;
		BattleSession session = game.startBattle(new WildEntry(1, CHICKEN, 2, 1));

		game.act(session, BattleChoice.attack());

		assertNull(goblin.held);
		assertEquals(0, game.data().heldCount(HeldItem.REDBERRIES));
	}

	@Test
	public void farmingOnlyFindsTheBerriesItsLevelAllows()
	{
		game.farmingFrom(() -> 10);
		for (int i = 0; i < 200; i++)
			game.addSkillXp("FARMING", 5_000);

		assertTrue(game.data().heldCount(HeldItem.REDBERRIES) > 0);
		assertEquals(0, game.data().heldCount(HeldItem.CADAVA_BERRIES));
		assertEquals(Arrays.asList(HeldItem.WHETSTONE), HeldItem.forSkill("SMITHING", 1));
	}

	@Test
	public void theFarmingLevelIsReadAtEachFind()
	{
		int[] level = {1};
		game.farmingFrom(() -> level[0]);
		for (int i = 0; i < 50; i++)
			game.addSkillXp("FARMING", 5_000);

		assertEquals(0, game.data().heldCount(HeldItem.REDBERRIES));

		level[0] = 10;
		for (int i = 0; i < 200; i++)
			game.addSkillXp("FARMING", 5_000);

		assertTrue(game.data().heldCount(HeldItem.REDBERRIES) > 0);
	}

	@Test
	public void aSaveFromBeforeHeldItemsHasNone()
	{
		SaveData old = new SaveData();
		old.heldItems = null;

		old.sanitized();

		assertTrue(old.heldItems.isEmpty());
	}

	@Test
	public void everyItemHasAPicture()
	{
		for (HeldItem item : HeldItem.values())
			assertNotNull(item.label(), HeldIcons.source(item, 32));
	}
}
