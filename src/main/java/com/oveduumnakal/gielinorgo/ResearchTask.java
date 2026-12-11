/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/** One research task and how far along it is. Immutable, with no RuneLite types. */
final class ResearchTask
{
	private final String label;
	private final int have;
	private final int need;

	/**
	 * Describes a task.
	 *
	 * @param label what it asks, such as {@code Catch 3}
	 * @param have how much is done; more than {@code need} counts as {@code need}
	 * @param need how much it asks for, at least 1
	 */
	ResearchTask(String label, int have, int need)
	{
		this.label = label;
		this.need = Math.max(1, need);
		this.have = Math.max(0, Math.min(have, this.need));
	}

	/** @return whether the task is finished */
	boolean done()
	{
		return have >= need;
	}

	/** @return the task with its progress, such as {@code Catch 3 (1/3)} or {@code Evolve one (done)} */
	String text()
	{
		if (done())
			return label + " (done)";

		return need > 1 ? label + " (" + have + "/" + need + ")" : label;
	}
}
