/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Collections;
import java.util.Random;
import java.util.Set;

/** Catch chances and wild creature levels. Pure maths, no game state. */
final class CatchRules
{
	/** Lowest catch chance, however strong the monster. */
	static final double MIN_CHANCE = 0.05;

	/** Highest catch chance, however weak the monster. */
	static final double MAX_CHANCE = 0.95;

	/** Multiplier on the catch chance for a wild creature that just lost a battle. */
	static final double WEAKENED_BONUS = 1.5;

	/**
	 * Multiplier on the catch chance while a wild creature that just lost a battle still lies knocked out. It
	 * replaces {@link #WEAKENED_BONUS}; the two are never multiplied together. It matches the best odds a throw
	 * can have in the middle of a battle, so winning first is no better than catching a creature you weakened.
	 */
	static final double KNOCKED_OUT_BONUS = 1.5;

	/** Most a catch chance grows while a battle is on: the share of health lost times this, added to 1. */
	static final double BATTLE_BONUS = 0.5;

	/** Multiplier on the catch chance in a battle while the creature is frozen or stunned. */
	static final double SKIPPING_STATUS_BONUS = 1.5;

	/** Multiplier on the catch chance in a battle while the creature is poisoned, envenomed or burned. */
	static final double DAMAGING_STATUS_BONUS = 1.25;

	/** Chance that a creature runs away after breaking out of a jar. */
	static final double FLEE_CHANCE = 0.3;

	/** OSRS XP in one drop that would make a specialty jar certain, before {@link #MAX_SPECIALTY_CHANCE}. */
	static final double XP_PER_SPECIALTY_JAR = 20_000.0;

	/** Highest chance a single XP drop has to turn up a specialty jar. */
	static final double MAX_SPECIALTY_CHANCE = 0.5;

	private static final double CHANCE_PIVOT = 60.0;

	private CatchRules()
	{
	}

	/**
	 * Chance that one throw catches a monster with no traits.
	 *
	 * @param jar the jar thrown
	 * @param combatLevel the monster's combat level
	 * @param weakened whether the monster just lost a battle to the player
	 * @return the chance, from {@link #MIN_CHANCE} to {@link #MAX_CHANCE}
	 */
	static double chance(JarType jar, int combatLevel, boolean weakened)
	{
		return chance(jar, combatLevel, weakened, Collections.emptySet());
	}

	/**
	 * Chance that one throw catches a monster.
	 *
	 * @param jar the jar thrown
	 * @param combatLevel the monster's combat level
	 * @param weakened whether the monster just lost a battle to the player
	 * @param traits the monster's traits, which a specialty jar may be good at
	 * @return the chance, from {@link #MIN_CHANCE} to {@link #MAX_CHANCE}
	 */
	static double chance(JarType jar, int combatLevel, boolean weakened, Set<Trait> traits)
	{
		return chance(jar, combatLevel, weakened, traits, false);
	}

	/**
	 * Chance that one throw catches a monster that may lie knocked out.
	 *
	 * @param jar the jar thrown
	 * @param combatLevel the monster's combat level
	 * @param weakened whether the monster just lost a battle to the player
	 * @param traits the monster's traits, which a specialty jar may be good at
	 * @param knockedOut whether the monster still lies knocked out; {@link #KNOCKED_OUT_BONUS} then applies
	 *     instead of {@link #WEAKENED_BONUS}
	 * @return the chance, from {@link #MIN_CHANCE} to {@link #MAX_CHANCE}
	 */
	static double chance(JarType jar, int combatLevel, boolean weakened, Set<Trait> traits, boolean knockedOut)
	{
		double base = jar.bonusAgainst(traits) * CHANCE_PIVOT / (CHANCE_PIVOT + Math.max(0, combatLevel));
		if (knockedOut)
			base *= KNOCKED_OUT_BONUS;
		else if (weakened)
			base *= WEAKENED_BONUS;

		return Math.max(MIN_CHANCE, Math.min(MAX_CHANCE, base));
	}

	/**
	 * Chance that a jar thrown in the middle of a battle catches the creature still standing. The more health it has
	 * lost, the better: {@code 1 + 0.5 * share lost}, so {@code 1.0} at full health and {@code 1.5} near zero. The
	 * weakened and knocked-out bonuses do not apply, since the battle is not over.
	 *
	 * @param jar the jar thrown
	 * @param combatLevel the monster's combat level
	 * @param traits the monster's traits, which a specialty jar may be good at
	 * @param healthLeft the share of full health the monster has left, from 0 to 1
	 * @return the chance, from {@link #MIN_CHANCE} to {@link #MAX_CHANCE}
	 */
	static double inBattle(JarType jar, int combatLevel, Set<Trait> traits, double healthLeft)
	{
		return inBattle(jar, combatLevel, traits, healthLeft, null);
	}

	/**
	 * Chance that a jar thrown in the middle of a battle catches a creature that may have a status. The health bonus
	 * of {@link #inBattle(JarType, int, Set, double)} is multiplied by {@link #statusBonus}.
	 *
	 * @param jar the jar thrown
	 * @param combatLevel the monster's combat level
	 * @param traits the monster's traits, which a specialty jar may be good at
	 * @param healthLeft the share of full health the monster has left, from 0 to 1
	 * @param status the status the monster has, or null for none
	 * @return the chance, from {@link #MIN_CHANCE} to {@link #MAX_CHANCE}
	 */
	static double inBattle(JarType jar, int combatLevel, Set<Trait> traits, double healthLeft, Status status)
	{
		double lost = Math.max(0.0, Math.min(1.0, 1.0 - healthLeft));
		double base = jar.bonusAgainst(traits) * CHANCE_PIVOT / (CHANCE_PIVOT + Math.max(0, combatLevel));
		double bonus = (1.0 + BATTLE_BONUS * lost) * statusBonus(status);
		return Math.max(MIN_CHANCE, Math.min(MAX_CHANCE, base * bonus));
	}

	/**
	 * What a status multiplies the catch chance by.
	 *
	 * @param status the status, or null for none
	 * @return {@link #SKIPPING_STATUS_BONUS}, {@link #DAMAGING_STATUS_BONUS} or 1
	 */
	static double statusBonus(Status status)
	{
		if (status == null)
			return 1.0;

		return status.skipping() ? SKIPPING_STATUS_BONUS : DAMAGING_STATUS_BONUS;
	}

	/**
	 * Level a wild creature appears at. Stronger monsters appear at higher levels, with a spread of one level
	 * either way.
	 *
	 * @param combatLevel the monster's combat level
	 * @param random the source of the spread
	 * @return the creature level, 1 to 99
	 */
	static int wildLevel(int combatLevel, Random random)
	{
		int spread = random.nextInt(3) - 1;
		return Math.max(1, Math.min(XpRules.MAX_LEVEL, usualWildLevel(combatLevel) + spread));
	}

	/**
	 * @param combatLevel the monster's combat level
	 * @return the level in the middle of the spread {@link #wildLevel} rolls
	 */
	static int usualWildLevel(int combatLevel)
	{
		int base = (int) Math.round(Math.sqrt(Math.max(1, combatLevel)) * 3);
		return Math.max(1, Math.min(XpRules.MAX_LEVEL, base));
	}

	/**
	 * Chance that one XP drop turns up the skill's specialty jar. It grows with the size of the drop, so slow
	 * big-XP actions and fast small-XP actions find jars at about the same rate per XP.
	 *
	 * @param xpGained OSRS XP in the drop
	 * @return the chance, from 0 to {@link #MAX_SPECIALTY_CHANCE}
	 */
	static double specialtyDropChance(int xpGained)
	{
		return Math.max(0.0, Math.min(MAX_SPECIALTY_CHANCE, xpGained / XP_PER_SPECIALTY_JAR));
	}

	/**
	 * Trainer XP for a successful catch.
	 *
	 * @param wildLevel the level of the creature caught
	 * @return the trainer XP earned
	 */
	static long catchXp(int wildLevel)
	{
		return 20L + wildLevel;
	}
}
