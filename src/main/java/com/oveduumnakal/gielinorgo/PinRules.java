/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * The rules for what can be pinned to the on-screen boxes: how many eggs and how many tasks fit, how long a finished
 * line stays, and the words for why a pin is refused. It has no RuneLite types and no clock.
 */
final class PinRules
{
	/** Most eggs, and most tasks, pinned at once. Each kind has its own box, and it keeps the boxes small. */
	static final int MAX_PINS = 5;

	/** How long a "Done!" or "Hatched!" line stays on its box, in milliseconds. */
	static final long DONE_HOLD_MS = 4000L;

	/** The reason an egg pin is refused when the eggs box already holds {@link #MAX_PINS} eggs. */
	static final String EGGS_FULL = "Pinned eggs are full (" + MAX_PINS + ")";

	/** The reason a task pin is refused when the tasks box already holds {@link #MAX_PINS} tasks. */
	static final String TASKS_FULL = "Pinned tasks are full (" + MAX_PINS + ")";

	/** The reason a finished task cannot be pinned. */
	static final String DONE = "Already done";

	private PinRules()
	{
	}

	/**
	 * Decides whether a pin button may be pressed.
	 *
	 * @param kind whether it pins a task or an egg
	 * @param count how many things of that kind are pinned now
	 * @param alreadyPinned whether this thing is one of them, so the press would unpin it
	 * @param finished whether this is a task that is already finished
	 * @return null when the press is allowed (unpinning always is), otherwise the reason it is refused
	 */
	static String canPin(TrackerView.Kind kind, int count, boolean alreadyPinned, boolean finished)
	{
		if (alreadyPinned)
			return null;

		if (finished)
			return DONE;

		if (count < MAX_PINS)
			return null;

		return kind == TrackerView.Kind.EGG ? EGGS_FULL : TASKS_FULL;
	}
}
