/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/** The numbers behind held items: how strong they are and how often they are found. No game types. */
final class HeldRules
{
	/** What a style booster multiplies its style's damage by. */
	static final double STYLE_BOOST = 1.10;

	/** The share of full health a Cooked meal gives back after each round. */
	static final double MEAL_SHARE = 1.0 / 16;

	/** The share of health below which Redberries, Cadava berries and Dwellberries are eaten. */
	static final double EAT_BELOW = 0.5;

	/** The share of full health Redberries give back. */
	static final double BERRY_HEAL = 0.25;

	/** What Cadava berries multiply attack by, and Dwellberries defence. */
	static final double BERRY_RAISE = 1.25;

	/** OSRS XP in one drop that makes up one whole chance of finding a lasting item. */
	static final double XP_PER_ITEM = 120_000;

	/** OSRS Farming XP in one drop that makes up one whole chance of finding berries, which are used up. */
	static final double XP_PER_BERRY = 5_000;

	/** The most likely one XP drop gets to turn something up. */
	static final double MAX_XP_CHANCE = 0.3;

	/** Chance that a battle win drops a held item. */
	static final double WIN_CHANCE = 0.02;

	private HeldRules()
	{
	}

	/**
	 * @param berries whether the drop would be berries
	 * @param xpGained OSRS XP in the drop
	 * @return the chance, from 0 to {@link #MAX_XP_CHANCE}
	 */
	static double xpChance(boolean berries, int xpGained)
	{
		return Math.max(0.0, Math.min(MAX_XP_CHANCE, xpGained / (berries ? XP_PER_BERRY : XP_PER_ITEM)));
	}
}
