/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/** The catch chain as the window and the pinned box show it. Immutable, with no RuneLite types. */
final class ChainView
{
	/** The id of the chain's line in the pinned tasks box. */
	static final String LINE_ID = "chain";

	private final String species;
	private final int count;
	private final boolean pinned;

	/**
	 * Describes a chain.
	 *
	 * @param species the chained species' name
	 * @param count catches of it in a row, at least 1
	 * @param pinned whether the chain is pinned to the game screen
	 */
	ChainView(String species, int count, boolean pinned)
	{
		this.species = species;
		this.count = count;
		this.pinned = pinned;
	}

	/** @return catches in a row */
	int count()
	{
		return count;
	}

	/** @return whether the chain is pinned to the game screen */
	boolean pinned()
	{
		return pinned;
	}

	/** @return the chain in words, see {@link ChainRules#line} */
	String text()
	{
		return ChainRules.line(species, count);
	}

	/** @return the chain's line in the pinned tasks box, with its progress to the next step */
	TrackerView.Line trackerLine()
	{
		int next = ChainRules.nextStep(count);
		String value = next > 0 ? count + " / " + next : count + " \u00B7 x" + ChainRules.multiplier(count);
		double fraction = next > 0 ? (double) count / next : 1.0;
		return new TrackerView.Line(TrackerView.Kind.TASK, LINE_ID, species + " chain", value, fraction, null, false);
	}
}
