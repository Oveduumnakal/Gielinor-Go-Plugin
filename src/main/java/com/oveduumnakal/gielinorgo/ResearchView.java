/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One species' research as the Creature Log shows it. Immutable, with no RuneLite types. */
final class ResearchView
{
	private final List<ResearchTask> tasks;

	/**
	 * Wraps a species' tasks.
	 *
	 * @param tasks the tasks, from {@link ResearchRules#tasks}
	 */
	ResearchView(List<ResearchTask> tasks)
	{
		this.tasks = Collections.unmodifiableList(new ArrayList<>(tasks));
	}

	/** @return how many tasks are finished */
	int done()
	{
		int count = 0;
		for (ResearchTask task : tasks)
		{
			if (task.done())
				count++;
		}

		return count;
	}

	/** @return whether every task is finished */
	boolean complete()
	{
		return !tasks.isEmpty() && done() == tasks.size();
	}

	/** @return one line: the level and the next task to do, such as {@code Research 1/4: Catch 3 (2/3)} */
	String summary()
	{
		for (ResearchTask task : tasks)
		{
			if (!task.done())
				return "Research " + done() + "/" + tasks.size() + ": " + task.text();
		}

		return "Research complete";
	}

	/** @return the level on one line and then every task, for the tooltip */
	List<String> lines()
	{
		List<String> lines = new ArrayList<>();
		lines.add("Research " + done() + "/" + tasks.size());
		for (ResearchTask task : tasks)
			lines.add("- " + task.text());

		return lines;
	}
}
