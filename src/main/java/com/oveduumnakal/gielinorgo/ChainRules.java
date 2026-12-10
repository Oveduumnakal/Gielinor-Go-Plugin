/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * Catch chains: catching one species again and again makes its wild creatures gilded more often. Catching another
 * species, or the chained one running away, ends the chain; a creature that only breaks free does not. It has no
 * RuneLite types.
 */
final class ChainRules
{
	/** Catches in a row from which the gilded odds are doubled. */
	static final int DOUBLE_FROM = 10;

	/** Catches in a row from which the gilded odds are tripled. */
	static final int TRIPLE_FROM = 20;

	/** Catches in a row from which the gilded odds are four times as good. */
	static final int QUADRUPLE_FROM = 31;

	private ChainRules()
	{
	}

	/**
	 * @param count catches of one species in a row
	 * @return what the chain multiplies that species' gilded odds by, 1 to 4
	 */
	static int multiplier(int count)
	{
		if (count >= QUADRUPLE_FROM)
			return 4;

		if (count >= TRIPLE_FROM)
			return 3;

		return count >= DOUBLE_FROM ? 2 : 1;
	}

	/**
	 * @param count catches of one species in a row
	 * @return the count at which the odds next get better, or 0 when they are as good as they get
	 */
	static int nextStep(int count)
	{
		if (count < DOUBLE_FROM)
			return DOUBLE_FROM;

		if (count < TRIPLE_FROM)
			return TRIPLE_FROM;

		return count < QUADRUPLE_FROM ? QUADRUPLE_FROM : 0;
	}

	/**
	 * @param species the chained species' name
	 * @param count catches of it in a row
	 * @return the chain in words, such as {@code Goblin chain: 14 (gilded x2)}
	 */
	static String line(String species, int count)
	{
		int multiplier = multiplier(count);
		String text = species + " chain: " + count;
		return multiplier > 1 ? text + " (gilded x" + multiplier + ")" : text;
	}
}
