/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Runs steered battles through the director with a fake scene: prompts, timeouts, forfeits and hand-overs. */
public class BattleDirectorTest
{
	private static final Species CHICKEN = new Species("Chicken", 1, CombatType.STAB);
	private static final Species GOBLIN = new Species("Goblin", 13, CombatType.STAB);
	private static final Species DRAGON = new Species("King Black Dragon", 276, CombatType.STAB);

	/** A scene that records what it is told. */
	private static final class FakeScene implements BattleDirector.Scene
	{
		private boolean alive = true;
		private boolean ready;
		private final List<String> told = new ArrayList<>();

		@Override
		public boolean active()
		{
			return alive;
		}

		@Override
		public boolean waiting()
		{
			return ready;
		}

		@Override
		public void append(TurnResult turn)
		{
			ready = false;
			told.add("append " + turn.hits().size());
		}

		@Override
		public void finishWith(boolean won)
		{
			told.add("finish " + won);
		}

		@Override
		public void showLead(Combatant entered)
		{
			told.add("lead " + entered.name());
		}

		@Override
		public void runAway()
		{
			told.add("run");
		}

		@Override
		public void end()
		{
			told.add("end");
		}
	}

	/** A random source that plays fixed rolls for the doubles once armed, so a throw can be made to land or break. */
	private static final class Scripted extends Random
	{
		private boolean armed;
		private double[] rolls = {0.0};
		private int at;

		void arm(double... next)
		{
			armed = true;
			rolls = next;
			at = 0;
		}

		@Override
		public double nextDouble()
		{
			return armed ? rolls[Math.min(at++, rolls.length - 1)] : super.nextDouble();
		}
	}

	private final List<String> shown = new ArrayList<>();
	private final List<String> thrown = new ArrayList<>();
	private final List<List<BattleLine>> closings = new ArrayList<>();
	private long now = 1_000_000L;
	private int seconds = 10;
	private GoGame game;
	private BattleDirector director;

	@Before
	public void setUp()
	{
		build(new Random(5));
	}

	private void build(Random random)
	{
		SpeciesTable table = new SpeciesTable(Arrays.asList(CHICKEN, GOBLIN, DRAGON));
		Champion lumbridge = new Champion("lumbridge", "Lumbridge", 3201, 3200, 3260, 3250, Arrays.asList(
			new Champion.Member("Chicken", 2)), JarType.IRON, 3);
		game = new GoGame(table, new EvolutionTable(Arrays.asList(), table), new ChampionTable(
			Arrays.asList(lumbridge), table), random, () -> now, notice ->
			{
			});
		director = new BattleDirector(game, () -> seconds, new BattleDirector.Listener()
		{
			@Override
			public void turn(BattleSession session, TurnResult turn, List<BattleLine> closing, boolean hasScene)
			{
				shown.add(turn.status() + (hasScene ? " scene" : " text"));
				closings.add(closing);
			}

			@Override
			public void jarThrown(BattleSession session, JarType jar, CatchOutcome outcome)
			{
				thrown.add(jar + " " + outcome);
			}
		});
	}

	private BattleSession start(Species foe, int level, Creature... team)
	{
		game.data().team.addAll(Arrays.asList(team));
		return game.startBattle(new WildEntry(1, foe, level, 1));
	}

	private Creature creature(String key, int level)
	{
		return new Creature(key, level, now);
	}

	@Test
	public void aBattleWithNoSceneWaitsForAChoiceAtOnceAndAgainAfterEachTurn()
	{
		BattleSession session = start(DRAGON, 60, creature("king black dragon", 60));
		director.begin(session, null);

		assertTrue(director.active());
		assertTrue(director.promptOpen());
		assertNotNull(director.view());

		assertTrue(director.choose(BattleChoice.attack()));

		assertEquals(1, shown.size());
		assertTrue(shown.get(0).endsWith("text"));
		if (!session.over())
			assertTrue(director.promptOpen());
	}

	@Test
	public void aSceneKeepsThePromptShutUntilItWaitsAndThenOpensIt()
	{
		FakeScene scene = new FakeScene();
		director.begin(start(DRAGON, 60, creature("king black dragon", 60)), scene);

		director.gameTick(false);

		assertFalse(director.promptOpen());
		assertNull(director.view());
		assertFalse("no choice before the prompt opens", director.choose(BattleChoice.attack()));

		scene.ready = true;
		director.gameTick(false);

		assertTrue(director.promptOpen());
		assertEquals(10, director.view().secondsLeft());
		assertEquals(1.0, director.view().timeLeft(), 0.0);
	}

	@Test
	public void aChoiceGoesToTheSceneAndTheBattleWaitsForItToFinishTheTurn()
	{
		FakeScene scene = new FakeScene();
		director.begin(start(GOBLIN, 30, creature("goblin", 30)), scene);
		scene.ready = true;
		director.gameTick(false);

		assertTrue(director.choose(BattleChoice.attack()));

		assertFalse(director.promptOpen());
		assertEquals(1, scene.told.size());
		assertTrue(scene.told.get(0).startsWith("append"));
		assertTrue(shown.get(0).endsWith("scene"));
	}

	@Test
	public void aWonBattleEndsTheSceneWithAWinAndTakesNoMoreChoices()
	{
		FakeScene scene = new FakeScene();
		director.begin(start(CHICKEN, 2, creature("king black dragon", 60)), scene);
		scene.ready = true;
		director.gameTick(false);

		director.choose(BattleChoice.attack());

		assertEquals(Arrays.asList("append 1", "finish true"), scene.told);
		assertFalse(director.active());
		assertEquals(1, closings.get(0).size());
		assertFalse(director.choose(BattleChoice.attack()));
	}

	@Test
	public void aLostBattleEndsTheSceneWithALoss()
	{
		FakeScene scene = new FakeScene();
		director.begin(start(DRAGON, 80, creature("chicken", 1)), scene);
		scene.ready = true;
		director.gameTick(false);

		director.choose(BattleChoice.attack());

		assertEquals("finish false", scene.told.get(scene.told.size() - 1));
		assertFalse(director.active());
	}

	@Test
	public void noChoiceInTimeMeansTheCreatureAttacks()
	{
		BattleSession session = start(DRAGON, 60, creature("king black dragon", 60));
		director.begin(session, null);
		int limit = TurnClock.ticksFor(10);

		for (int i = 1; i < limit; i++)
		{
			director.gameTick(false);
			assertEquals("tick " + i, 0, shown.size());
		}

		director.gameTick(false);

		assertEquals(1, shown.size());
		assertTrue(session.state().totalAttacks() > 0);
	}

	@Test
	public void theTimePerTurnComesFromTheSetting()
	{
		seconds = 5;
		director.begin(start(DRAGON, 60, creature("king black dragon", 60)), null);

		assertEquals(5, director.view().secondsLeft());

		for (int i = 0; i < TurnClock.ticksFor(5); i++)
			director.gameTick(false);

		assertEquals(1, shown.size());
	}

	@Test
	public void noChoiceInTimeAfterAFaintStepsInTheNextCreature()
	{
		BattleSession session = start(DRAGON, 80, creature("chicken", 1), creature("goblin", 30));
		director.begin(session, null);
		director.choose(BattleChoice.attack());
		assertTrue(session.state().needsSwitch());

		for (int i = 0; i < TurnClock.ticksFor(10); i++)
			director.gameTick(false);

		assertFalse(session.state().needsSwitch());
		assertEquals(1, session.state().myIndex());
	}

	@Test
	public void aSwitchShowsTheNewLeadOnTheScene()
	{
		FakeScene scene = new FakeScene();
		director.begin(start(GOBLIN, 30, creature("goblin", 30), creature("chicken", 3)), scene);
		scene.ready = true;
		director.gameTick(false);

		director.choose(BattleChoice.switchTo(1));

		assertEquals(Arrays.asList("lead Chicken", "append 1"), scene.told);
	}

	/** Starts an automatic battle in text against a goblin and returns the goblin. */
	private WildEntry automatic(Scripted random)
	{
		build(random);
		WildEntry foe = new WildEntry(1, GOBLIN, 30, 1);
		game.data().team.add(creature("goblin", 30));
		director.beginAutomatic(game.startAutoBattle(foe), null);
		return foe;
	}

	private void ticks(int count)
	{
		for (int i = 0; i < count; i++)
			director.gameTick(false);
	}

	@Test
	public void anAutomaticBattlePlaysATurnEveryFewTicksWithNoPrompt()
	{
		automatic(new Scripted());

		ticks(BattleDirector.TEXT_PAUSE - 1);
		assertTrue(shown.isEmpty());
		assertFalse(director.promptOpen());

		ticks(1);
		assertEquals(1, shown.size());
		ticks(200 * BattleDirector.TEXT_PAUSE);
		assertFalse(director.active());
	}

	@Test
	public void runningFromAnAutomaticBattlePaysNothing()
	{
		Scripted random = new Scripted();
		WildEntry foe = automatic(random);
		ticks(BattleDirector.TEXT_PAUSE);
		random.arm(0.0);

		assertTrue(director.flee());
		ticks(BattleDirector.TEXT_PAUSE);

		assertFalse(director.active());
		assertEquals("RAN text", shown.get(shown.size() - 1));
		assertTrue(foe.battled());
		assertEquals(0, game.data().battlesWon);
	}

	@Test
	public void aFailedTryToRunLeavesTheBattleOnAndIsNotRepeated()
	{
		Scripted random = new Scripted();
		automatic(random);
		random.arm(0.999);

		director.flee();
		ticks(BattleDirector.TEXT_PAUSE);

		assertTrue(director.active());
		assertEquals("ONGOING text", shown.get(0));
		assertFalse(director.fleeing());
	}

	/** Starts an automatic battle in text with a hurt lead that outlasts a few turns, holding two salves. */
	private void hurtAutomatic()
	{
		Creature lead = creature("king black dragon", 60);
		lead.hpFraction = 0.5;
		lead.hpStampMs = now;
		game.data().team.add(lead);
		game.data().addItems(ItemType.SMALL_SALVE, 2);
		director.beginAutomatic(game.startAutoBattle(new WildEntry(1, DRAGON, 60, 1)), null);
	}

	private static BattleChoice salve()
	{
		return BattleChoice.item(ItemType.SMALL_SALVE, 0);
	}

	@Test
	public void aQueuedItemTakesThePlaceOfTheNextAttackAndIsSpentOnce()
	{
		hurtAutomatic();

		assertTrue(director.queueItem(salve()));
		assertEquals("nothing is spent before the turn", 2, game.data().itemCount(ItemType.SMALL_SALVE));
		ticks(BattleDirector.TEXT_PAUSE);

		assertEquals(1, game.data().itemCount(ItemType.SMALL_SALVE));
		BattleState state = director.session().state();
		assertEquals("the lead did not attack", 1.0, state.foe().hpFraction(), 0.0);
		ticks(BattleDirector.TEXT_PAUSE);
		assertEquals(1, game.data().itemCount(ItemType.SMALL_SALVE));
	}

	@Test
	public void aQueuedSwitchBringsTheCreatureInInPlaceOfTheNextAttack()
	{
		Creature lead = creature("king black dragon", 60);
		lead.hpFraction = 0.5;
		lead.hpStampMs = now;
		game.data().team.add(lead);
		game.data().team.add(creature("chicken", 3));
		director.beginAutomatic(game.startAutoBattle(new WildEntry(1, DRAGON, 60, 1)), null);
		BattleState state = director.session().state();
		int other = state.switchTargets().get(0);

		assertTrue(director.queueSwitch(BattleChoice.switchTo(other)));
		ticks(BattleDirector.TEXT_PAUSE);

		assertEquals(other, state.myIndex());
	}

	@Test
	public void aSwitchToACreatureThatIsNotThereIsNotQueued()
	{
		hurtAutomatic();

		assertFalse(director.queueSwitch(BattleChoice.switchTo(7)));
		assertFalse(director.queueSwitch(salve()));
	}

	@Test
	public void anItemThatWouldDoNothingIsKeptAndTheCreatureAttacks()
	{
		hurtAutomatic();
		game.data().addItems(ItemType.REVIVE, 1);

		director.queueItem(BattleChoice.item(ItemType.REVIVE, 0));
		ticks(BattleDirector.TEXT_PAUSE);

		assertEquals(1, game.data().itemCount(ItemType.REVIVE));
		assertEquals(1, shown.size());
	}

	@Test
	public void runningReplacesAQueuedItemAndAnItemReplacesRunning()
	{
		hurtAutomatic();

		director.queueItem(salve());
		director.flee();
		assertTrue(director.fleeing());

		director.queueItem(salve());
		assertFalse(director.fleeing());
	}

	@Test
	public void aQueuedItemIsKeptWhenThePlayerWalksAwayOrLeaves()
	{
		hurtAutomatic();
		director.queueItem(salve());
		director.gameTick(true);
		assertFalse(director.active());
		assertEquals(2, game.data().itemCount(ItemType.SMALL_SALVE));

		game.data().team.clear();
		build(new Random(5));
		hurtAutomatic();
		director.queueItem(salve());
		director.settle();
		assertEquals(2, game.data().itemCount(ItemType.SMALL_SALVE));
	}

	@Test
	public void noItemIsQueuedWithoutAnAutomaticBattle()
	{
		assertFalse(director.queueItem(salve()));
	}

	@Test
	public void aQueuedJarIsThrownInPlaceOfTheNextAttackAndACatchEndsTheBattle()
	{
		Scripted random = new Scripted();
		automatic(random);
		game.data().addJars(JarType.BRONZE, 2);
		int jars = game.data().jarCount(JarType.BRONZE);

		assertTrue(director.queueCatch(BattleChoice.catching(JarType.BRONZE)));
		assertEquals("nothing is spent before the turn", jars, game.data().jarCount(JarType.BRONZE));
		random.arm(0.0);
		ticks(BattleDirector.TEXT_PAUSE);

		assertEquals(Collections.singletonList("BRONZE CAUGHT"), thrown);
		assertFalse(director.active());
		assertEquals("CAUGHT text", shown.get(shown.size() - 1));
	}

	@Test
	public void aQueuedJarThatBreaksFreeLetsTheBattleGoOn()
	{
		Scripted random = new Scripted();
		automatic(random);
		game.data().addJars(JarType.BRONZE, 2);

		director.queueCatch(BattleChoice.catching(JarType.BRONZE));
		random.arm(0.99);
		ticks(BattleDirector.TEXT_PAUSE);

		assertEquals(Collections.singletonList("BRONZE BROKE_FREE"), thrown);
		assertTrue(director.active());
		ticks(BattleDirector.TEXT_PAUSE);
		assertEquals("the throw is not repeated", 1, thrown.size());
	}

	@Test
	public void aQueuedJarActsOutTheThrowOnTheSceneAndEndsIt()
	{
		Scripted random = new Scripted();
		build(random);
		FakeScene scene = new FakeScene();
		game.data().team.add(creature("goblin", 30));
		game.data().addJars(JarType.BRONZE, 2);
		director.beginAutomatic(game.startAutoBattle(new WildEntry(1, GOBLIN, 30, 1)), scene);

		director.queueCatch(BattleChoice.catching(JarType.BRONZE));
		random.arm(0.0);
		scene.ready = true;
		director.gameTick(false);

		assertEquals(Collections.singletonList("BRONZE CAUGHT"), thrown);
		assertEquals(Collections.singletonList("end"), scene.told);
		assertFalse(director.active());
	}

	@Test
	public void aJarThatCannotBeThrownLetsTheCreatureAttackInstead()
	{
		automatic(new Scripted());
		SaveData save = game.data();
		save.addJars(JarType.BRONZE, -save.jarCount(JarType.BRONZE));

		assertTrue(director.queueCatch(BattleChoice.catching(JarType.BRONZE)));
		ticks(BattleDirector.TEXT_PAUSE);

		assertTrue("nothing was thrown", thrown.isEmpty());
		assertEquals("the refused jar, then the attack, on the same tick",
			Arrays.asList("ONGOING text", "ONGOING text"), shown);
	}

	@Test
	public void aJarReplacesWhatWasQueuedAndANewerPickReplacesIt()
	{
		hurtAutomatic();

		director.flee();
		assertTrue(director.queueCatch(BattleChoice.catching(JarType.BRONZE)));
		assertFalse(director.fleeing());

		director.flee();
		assertTrue(director.fleeing());
	}

	@Test
	public void noJarIsQueuedOutsideAnAutomaticWildBattleOrWithoutAJar()
	{
		assertFalse(director.queueCatch(BattleChoice.catching(JarType.BRONZE)));

		hurtAutomatic();
		assertFalse(director.queueCatch(BattleChoice.catching(null)));
		assertFalse(director.queueCatch(salve()));
	}

	@Test
	public void walkingAwayFromAnAutomaticBattlePlaysItOutAndWritesTheResult()
	{
		WildEntry foe = automatic(new Scripted());

		director.gameTick(true);

		assertFalse(director.active());
		assertTrue(foe.battled());
		assertEquals(1, shown.size());
		assertFalse(shown.get(0).startsWith("RAN"));
		assertFalse(director.flee());
	}

	@Test
	public void runningEndsTheSceneWithNoRewards()
	{
		FakeScene scene = new FakeScene();
		WildEntry foe = new WildEntry(1, GOBLIN, 30, 1);
		game.data().team.add(creature("goblin", 30));
		director.begin(game.startBattle(foe), scene);
		scene.ready = true;
		director.gameTick(false);

		director.choose(BattleChoice.leave());

		assertEquals(Arrays.asList("run"), scene.told);
		assertFalse(director.active());
		assertTrue(foe.battled());
		assertEquals(0, game.data().battlesWon);
	}

	@Test
	public void leavingTheBattleEndsItAsRunning()
	{
		FakeScene scene = new FakeScene();
		WildEntry foe = new WildEntry(1, GOBLIN, 30, 1);
		game.data().team.add(creature("goblin", 30));
		director.begin(game.startBattle(foe), scene);

		director.gameTick(true);

		assertFalse(director.active());
		assertEquals(Arrays.asList("end"), scene.told);
		assertTrue(foe.battled());
		assertFalse(foe.weakened());
	}

	@Test
	public void aSceneThatEndedByItselfLeavesTheBattleGoingAsText()
	{
		FakeScene scene = new FakeScene();
		WildEntry foe = new WildEntry(1, GOBLIN, 30, 1);
		game.data().team.add(creature("goblin", 30));
		director.begin(game.startBattle(foe), scene);
		scene.alive = false;

		director.gameTick(false);

		assertTrue(director.active());
		assertFalse(foe.battled());
		assertTrue(director.promptOpen());
	}

	@Test
	public void aForfeitStillEndsABattleWhoseSceneEnded()
	{
		FakeScene scene = new FakeScene();
		WildEntry foe = new WildEntry(1, GOBLIN, 30, 1);
		game.data().team.add(creature("goblin", 30));
		director.begin(game.startBattle(foe), scene);
		scene.alive = false;

		director.gameTick(true);

		assertFalse(director.active());
		assertTrue(foe.battled());
	}

	@Test
	public void startingAnotherBattleEndsTheFirstAsRunning()
	{
		game.data().team.add(creature("goblin", 30));
		WildEntry first = new WildEntry(1, GOBLIN, 30, 1);
		WildEntry second = new WildEntry(2, GOBLIN, 30, 1);
		director.begin(game.startBattle(first), null);

		director.begin(game.startBattle(second), null);

		assertTrue(first.battled());
		assertFalse(second.battled());
		assertTrue(director.active());
	}

	@Test
	public void aJarThatCatchesIsHandedOverAndTheSceneIsLeftToTheCatchEffects()
	{
		FakeScene scene = new FakeScene();
		game.data().team.add(creature("king black dragon", 80));
		game.data().addJars(JarType.BRONZE, 300);
		director.begin(game.startBattle(new WildEntry(1, CHICKEN, 3, 1)), scene);
		int guard = 0;

		while (director.active() && guard++ < 200)
		{
			scene.ready = true;
			director.gameTick(false);
			director.choose(BattleChoice.catching(null));
		}

		assertFalse(director.active());
		assertEquals("BRONZE CAUGHT", thrown.get(thrown.size() - 1));
		assertTrue(thrown.stream().allMatch(line -> line.startsWith("BRONZE ")));
		assertFalse(scene.told.stream().anyMatch(line -> line.startsWith("finish")));
		assertEquals(thrown.size(), scene.told.size());
		assertEquals("end", scene.told.get(scene.told.size() - 1));
	}

	private FakeScene sceneMidBattle(Scripted random)
	{
		build(random);
		FakeScene scene = new FakeScene();
		game.data().team.add(creature("king black dragon", 80));
		game.data().addJars(JarType.BRONZE, 10);
		director.begin(game.startBattle(new WildEntry(1, DRAGON, 80, 1)), scene);
		scene.ready = true;
		director.gameTick(false);
		assertTrue(director.choose(BattleChoice.attack()));
		assertTrue(director.active());
		scene.ready = true;
		director.gameTick(false);
		return scene;
	}

	@Test
	public void aCatchMidBattleDropsTheQueuedBeatsAndEndsTheScene()
	{
		Scripted random = new Scripted();
		FakeScene scene = sceneMidBattle(random);
		random.arm(0.0);

		assertTrue(director.choose(BattleChoice.catching(JarType.BRONZE)));

		assertEquals("BRONZE CAUGHT", thrown.get(thrown.size() - 1));
		assertFalse(director.active());
		assertEquals("end", scene.told.get(scene.told.size() - 1));
		assertEquals(1, Collections.frequency(scene.told, "end"));
		assertFalse(scene.told.stream().anyMatch(line -> line.startsWith("finish") || line.equals("run")));
	}

	@Test
	public void aFoeThatRunsOffMidBattleEndsTheSceneToo()
	{
		Scripted random = new Scripted();
		FakeScene scene = sceneMidBattle(random);
		random.arm(0.99, 0.0);

		assertTrue(director.choose(BattleChoice.catching(JarType.BRONZE)));

		assertEquals("BRONZE FLED", thrown.get(thrown.size() - 1));
		assertFalse(director.active());
		assertEquals("end", scene.told.get(scene.told.size() - 1));
		assertEquals(1, Collections.frequency(scene.told, "end"));
	}

	@Test
	public void aJarThatBreaksFreeKeepsTheSceneGoing()
	{
		Scripted random = new Scripted();
		FakeScene scene = sceneMidBattle(random);
		random.arm(0.99);

		assertTrue(director.choose(BattleChoice.catching(JarType.BRONZE)));

		assertEquals("BRONZE BROKE_FREE", thrown.get(thrown.size() - 1));
		assertTrue(director.active());
		assertFalse(scene.told.contains("end"));
	}

	@Test
	public void aJarThatCannotBeThrownKeepsThePromptOpenAndTheClockGoing()
	{
		game.data().team.add(creature("goblin", 30));
		SaveData save = game.data();
		save.addJars(JarType.BRONZE, -save.jarCount(JarType.BRONZE));
		director.begin(game.startBattle(new WildEntry(1, GOBLIN, 30, 1)), null);
		director.gameTick(false);
		director.gameTick(false);
		int left = director.view().secondsLeft();

		assertTrue(director.choose(BattleChoice.catching(null)));

		assertTrue(director.promptOpen());
		assertEquals(left, director.view().secondsLeft());
		assertTrue(shown.get(0).startsWith("ONGOING"));
		assertTrue("nothing was thrown", thrown.isEmpty());
	}

	@Test
	public void aChoiceTheBattleDoesNotAcceptChangesNothing()
	{
		game.data().team.add(creature("goblin", 30));
		director.begin(game.startBattle(new WildEntry(1, GOBLIN, 30, 1)), null);

		assertFalse(director.choose(BattleChoice.switchTo(3)));
		assertFalse(director.choose(BattleChoice.item()));

		assertTrue(director.promptOpen());
		assertEquals(0, shown.size());
	}

	@Test
	public void aChampionBattleHasNoJarsButTheSameChoices()
	{
		game.data().team.add(creature("king black dragon", 60));
		game.moveTo(3222, 3218, 0);
		FakeScene scene = new FakeScene();
		director.begin(game.startChallenge("lumbridge"), scene);
		scene.ready = true;
		director.gameTick(false);

		assertFalse(director.view().canCatch());

		director.choose(BattleChoice.attack());

		assertEquals(Arrays.asList("append 1", "finish true"), scene.told);
		assertEquals(1, game.data().battlesWon);
	}

	private FriendTurnBattle friendBattle(List<Combatant> mine, List<Combatant> theirs, boolean first,
		List<GielinorGoPartyMessage> sent)
	{
		return new FriendTurnBattle(5L, first ? 2L : 1L, first ? "Bob" : "Ann", first, mine, theirs, 99L, sent::add);
	}

	@Test
	public void aBattleWithAFriendWaitsForTheFriendThenShowsTheTurn()
	{
		game.data().team.add(creature("king black dragon", 60));
		List<GielinorGoPartyMessage> fromMe = new ArrayList<>();
		List<GielinorGoPartyMessage> fromFriend = new ArrayList<>();
		List<Combatant> mine = new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 1.0)));
		List<Combatant> theirs = new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0)));
		FriendTurnBattle mineBattle = friendBattle(mine, theirs, true, fromMe);
		FriendTurnBattle friendSide = friendBattle(
			new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0))),
			new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 1.0))), false, fromFriend);
		director.begin(game.startFriendBattle(mineBattle), null);

		director.gameTick(false);
		assertTrue(director.promptOpen());
		assertFalse(director.view().waitingForFriend());
		assertEquals("Bob", director.view().friendName());

		assertTrue(director.choose(BattleChoice.attack()));
		assertEquals(2, fromMe.size());
		assertTrue(shown.isEmpty());
		director.gameTick(false);
		assertTrue(director.view().waitingForFriend());
		assertFalse(director.choose(BattleChoice.attack()));

		friendSide.opened(now);
		friendSide.local(BattleChoice.attack(), now);
		GielinorGoPartyMessage reply = fromFriend.get(fromFriend.size() - 1);
		reply.setMemberId(2L);
		mineBattle.remote(reply, now);
		director.gameTick(false);

		assertEquals(1, shown.size());
		assertFalse(director.active());
	}

	private void playHealingTurn(FriendTurnBattle mineBattle, FriendTurnBattle friendSide,
		List<GielinorGoPartyMessage> fromFriend, BattleChoice choice)
	{
		director.gameTick(false);
		assertTrue(director.choose(choice));
		friendSide.opened(now);
		friendSide.local(BattleChoice.attack(), now);
		GielinorGoPartyMessage reply = fromFriend.get(fromFriend.size() - 1);
		reply.setMemberId(2L);
		mineBattle.remote(reply, now);
		director.gameTick(false);
	}

	@Test
	public void anItemUsedInABattleWithAFriendIsNeverTakenFromTheSave()
	{
		game.data().team.add(creature("king black dragon", 60));
		game.data().addItems(ItemType.SMALL_SALVE, 2);
		List<GielinorGoPartyMessage> fromMe = new ArrayList<>();
		List<GielinorGoPartyMessage> fromFriend = new ArrayList<>();
		FriendTurnBattle mineBattle = friendBattle(
			new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 0.5))),
			new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0))), true, fromMe);
		FriendTurnBattle friendSide = friendBattle(
			new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0))),
			new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 0.5))), false, fromFriend);
		director.begin(game.startFriendBattle(mineBattle), null);

		playHealingTurn(mineBattle, friendSide, fromFriend, BattleChoice.item(ItemType.SMALL_SALVE, 0));

		assertEquals(2, game.data().itemCount(ItemType.SMALL_SALVE));
		assertEquals(1, director.session().friendItemsLeft(ItemType.SMALL_SALVE));
		List<BattleView.ItemOption> options = director.view().items();
		assertEquals(1, options.get(0).count());
	}

	@Test
	public void anItemUsedFromThePanelDuringAFriendBattleDoesNotChangeTheBattlesItems()
	{
		game.data().team.add(creature("king black dragon", 60));
		game.data().addItems(ItemType.LARGE_SALVE, 1);
		List<GielinorGoPartyMessage> fromMe = new ArrayList<>();
		FriendTurnBattle mineBattle = friendBattle(
			new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 0.5))),
			new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0))), true, fromMe);
		director.begin(game.startFriendBattle(mineBattle), null);
		game.data().addItems(ItemType.LARGE_SALVE, -1);

		assertEquals(1, director.session().friendItemsLeft(ItemType.LARGE_SALVE));
		director.gameTick(false);
		assertTrue(director.choose(BattleChoice.item(ItemType.LARGE_SALVE, 0)));
		assertEquals(0, game.data().itemCount(ItemType.LARGE_SALVE));
	}

	@Test
	public void anItemTheBattleBeganWithoutCannotBeUsedInIt()
	{
		game.data().team.add(creature("king black dragon", 60));
		FriendTurnBattle mineBattle = friendBattle(
			new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 0.5))),
			new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0))), true, new ArrayList<>());
		director.begin(game.startFriendBattle(mineBattle), null);
		game.data().addItems(ItemType.LARGE_SALVE, 3);

		director.gameTick(false);

		assertFalse(director.choose(BattleChoice.item(ItemType.LARGE_SALVE, 0)));
	}

	@Test
	public void aTextBattleWithAFriendStartsTheClockAndTellsTheFriendAtOnce()
	{
		game.data().team.add(creature("king black dragon", 60));
		List<GielinorGoPartyMessage> sent = new ArrayList<>();
		FriendTurnBattle battle = friendBattle(new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 1.0))),
			new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0))), true, sent);

		director.begin(game.startFriendBattle(battle), null);
		battle.timeout(now + FriendTurnBattle.TURN_MS + FriendTurnBattle.GRACE_MS);

		assertEquals(GielinorGoPartyMessage.READY, sent.get(0).kind());
		assertEquals(FriendTurnBattle.End.SILENT, battle.ended());
	}

	@Test
	public void theSecondsShownInABattleWithAFriendCountDown()
	{
		game.data().team.add(creature("king black dragon", 60));
		FriendTurnBattle battle = friendBattle(new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 1.0))),
			new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0))), true, new ArrayList<>());
		director.begin(game.startFriendBattle(battle), null);
		director.gameTick(false);
		assertEquals(FriendTurnBattle.TURN_SECONDS, director.view().secondsLeft());

		for (int i = 0; i < 20; i++)
		{
			now += 600;
			director.gameTick(false);
		}

		assertEquals(FriendTurnBattle.TURN_SECONDS - 12, director.view().secondsLeft());
	}

	@Test
	public void leavingABattleWithAFriendTellsTheFriendAndEndsItWithNoResult()
	{
		game.data().team.add(creature("king black dragon", 60));
		List<GielinorGoPartyMessage> sent = new ArrayList<>();
		FriendTurnBattle battle = friendBattle(new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 1.0))),
			new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0))), true, sent);
		director.begin(game.startFriendBattle(battle), null);

		assertTrue(director.choose(BattleChoice.run()));

		assertFalse(director.active());
		assertEquals(GielinorGoPartyMessage.LEAVE, sent.get(sent.size() - 1).kind());
		assertEquals(0, game.data().battlesWon);
		assertTrue(shown.isEmpty());
	}

	@Test
	public void aFriendWhoLeavesEndsTheBattleOnTheNextTick()
	{
		game.data().team.add(creature("king black dragon", 60));
		FriendTurnBattle battle = friendBattle(new ArrayList<>(Arrays.asList(new Combatant(DRAGON, 60, 1.0))),
			new ArrayList<>(Arrays.asList(new Combatant(CHICKEN, 2, 1.0))), true, new ArrayList<>());
		director.begin(game.startFriendBattle(battle), null);
		battle.end(FriendTurnBattle.End.LEFT);

		director.gameTick(false);

		assertFalse(director.active());
	}
}
