/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A battle the player steers, from the first turn to the last: the engine, the saved creatures behind the player's
 * fighters, and what the battle is against, a wild creature or a City Champion. {@link GoGame} makes one with
 * {@code startBattle} or {@code startChallenge} and plays it with {@code act}; nothing is paid before the battle is
 * over. It holds no game client types.
 */
final class BattleSession
{
	private final BattleState state;
	private final List<Creature> fighters;
	private final double[] startHealth;
	private final WildEntry entry;
	private final Champion champion;
	private final BattleLine opening;
	private FriendTurnBattle friend;
	private final Map<ItemType, Integer> friendItems = new EnumMap<>(ItemType.class);
	private int eliteNumber;
	private boolean rematch;
	private boolean deferred;
	private List<BattleLine> verdict = Collections.emptyList();

	/**
	 * Builds a session.
	 *
	 * @param state the engine, with the player's fighters in the same order as {@code fighters}
	 * @param fighters the saved creatures the player's fighters stand for
	 * @param entry the wild creature fought, or null for a champion battle
	 * @param champion the champion fought, or null for a wild battle
	 * @param opening the line that starts the battle
	 */
	BattleSession(BattleState state, List<Creature> fighters, WildEntry entry, Champion champion, BattleLine opening)
	{
		this.state = state;
		this.fighters = Collections.unmodifiableList(new ArrayList<>(fighters));
		this.entry = entry;
		this.champion = champion;
		this.opening = state.stamped(opening);
		this.startHealth = new double[fighters.size()];
		for (int i = 0; i < startHealth.length; i++)
			startHealth[i] = fighter(i).hpFraction();
	}

	/**
	 * Marks the battle as one played turn by turn against a friend, whose choices arrive through the given battle.
	 * Such a battle pays nothing, writes nothing back to the save but the items used, and has no catch.
	 *
	 * @param battle the battle shared with the friend
	 * @return this session
	 */
	BattleSession friend(FriendTurnBattle battle)
	{
		this.friend = battle;
		return this;
	}

	/**
	 * Sets what the player may use of each item in a battle against a friend: a copy of what the player owned when
	 * the battle began. Items used in the battle count this down and never touch the save.
	 *
	 * @param owned how many of each item the player owned
	 * @return this session
	 */
	BattleSession friendItems(Map<ItemType, Integer> owned)
	{
		friendItems.clear();
		friendItems.putAll(owned);
		return this;
	}

	/**
	 * @param type an item
	 * @return how many of it the player may still use in this battle against a friend
	 */
	int friendItemsLeft(ItemType type)
	{
		return friendItems.getOrDefault(type, 0);
	}

	/**
	 * Uses up one of an item from the budget of a battle against a friend.
	 *
	 * @param type the item
	 * @return true when one was left to use
	 */
	boolean useFriendItem(ItemType type)
	{
		int left = friendItemsLeft(type);
		if (left <= 0)
			return false;

		friendItems.put(type, left - 1);
		return true;
	}

	/** @return the battle shared with a friend, or null when the battle is not one against a friend */
	FriendTurnBattle friendTurn()
	{
		return friend;
	}

	/**
	 * Marks the battle as one of the open Elite run, against the Elite team held as the champion.
	 *
	 * @param number which battle of the run this is, counted from 1
	 * @return this session
	 */
	BattleSession elite(int number)
	{
		this.eliteNumber = number;
		return this;
	}

	/**
	 * Marks the battle as a rematch with a City Champion, fought with the champion's second team.
	 *
	 * @return this session
	 */
	BattleSession rematch()
	{
		this.rematch = true;
		return this;
	}

	/**
	 * Marks the battle as played ahead of the screen: its turns are worked out, but the health, the result and the
	 * rewards are written to the save only when {@link GoGame#finishDeferred} is called.
	 *
	 * @return this session
	 */
	BattleSession deferred()
	{
		this.deferred = true;
		return this;
	}

	/** @return whether the result of the battle still waits to be written to the save */
	boolean isDeferred()
	{
		return deferred;
	}

	/** Notes that the result of a deferred battle was written to the save. */
	void settled()
	{
		this.deferred = false;
	}

	/** @return whether the battle is a rematch with a City Champion */
	boolean isRematch()
	{
		return rematch;
	}

	/** @return whether the battle is a battle of the Elite challenge */
	boolean isElite()
	{
		return eliteNumber > 0;
	}

	/** @return which battle of the Elite run this is, counted from 1, or 0 for any other battle */
	int eliteNumber()
	{
		return eliteNumber;
	}

	/**
	 * Keeps the lines that close an Elite battle, written when its result is settled.
	 *
	 * @param lines the lines
	 */
	void verdict(List<BattleLine> lines)
	{
		this.verdict = Collections.unmodifiableList(new ArrayList<>(lines));
	}

	/** @return the lines that close an Elite battle once it is settled, none before */
	List<BattleLine> verdict()
	{
		return verdict;
	}

	/** @return the engine */
	BattleState state()
	{
		return state;
	}

	/** @return whether the battle is against a wild creature, false for a City Champion */
	boolean wild()
	{
		return entry != null;
	}

	/** @return the wild creature fought, or null in a champion battle */
	WildEntry entry()
	{
		return entry;
	}

	/** @return the champion fought, or null in a wild battle */
	Champion champion()
	{
		return champion;
	}

	/** @return whether the battle is against the rival */
	boolean rival()
	{
		return champion != null && champion.rival();
	}

	/** @return the line that starts the battle */
	BattleLine opening()
	{
		return opening;
	}

	/** @return whether the battle is over */
	boolean over()
	{
		return state.ended() != null;
	}

	/**
	 * Finds one of the player's fighters.
	 *
	 * @param place its place in the team
	 * @return the fighter
	 */
	Combatant fighter(int place)
	{
		List<Combatant> team = state.team();
		return team.get(place);
	}

	/** @return the saved creatures behind the player's fighters, in the engine's team order */
	List<Creature> fighters()
	{
		return fighters;
	}

	/**
	 * Finds the creature a scene must put in the follower's place as the battle opens. That is the creature that
	 * opens, when it is not the one following the player, as when the lead is too tired to fight. Only meant for
	 * the start of a battle.
	 *
	 * @param follower the creature that follows the player
	 * @return the combatant that steps in, or null when the follower opens
	 */
	Combatant standIn(Creature follower)
	{
		return fighters.get(0) == follower ? null : state.mine();
	}

	/**
	 * Tells whether a fighter has lost health since the last time it was written to its saved creature.
	 *
	 * @param place the fighter's place in the team
	 * @return true when its health differs from what was written last
	 */
	boolean changed(int place)
	{
		return fighter(place).hpFraction() != startHealth[place];
	}

	/**
	 * Notes that a fighter's health was written to its saved creature.
	 *
	 * @param place the fighter's place in the team
	 */
	void written(int place)
	{
		startHealth[place] = fighter(place).hpFraction();
	}
}
