/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Remembers which wild creatures a fight hid, so the player can be told once, after it, that one is still there.
 * Holds no RuneLite types.
 */
final class AfterCombat
{
	/** The line said after a fight, however many creatures are waiting. */
	static final String LINE = "A wild creature is still waiting.";

	private final Set<Integer> hidden = new HashSet<>();

	/**
	 * Moves the rule on by one game tick.
	 *
	 * @param inCombat whether the player is in real combat, with the linger of {@link CombatWatch}
	 * @param hiddenNow the ids of the wild creatures hidden right now
	 * @param stillThere tells whether a wild id is still out and staying
	 * @return true on the one tick a fight has ended with a creature it hid still there
	 */
	boolean due(boolean inCombat, Collection<Integer> hiddenNow, IntPredicate stillThere)
	{
		if (inCombat)
		{
			hidden.addAll(hiddenNow);
			return false;
		}

		boolean waiting = hidden.stream()
			.anyMatch(stillThere::test);
		hidden.clear();
		return waiting;
	}
}
