/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.List;

/**
 * Where the first-run intro stands: the line being said, how much of it the typewriter has shown, and the choices the
 * player has made but not yet confirmed. It decides what a click, Back and Skip do. Nothing is written from here; the
 * caller writes a choice when {@link #confirm} hands it back. Times come from the caller. Holds no RuneLite types.
 */
final class IntroFlow
{
	/** How many characters the typewriter shows each second. */
	static final int CHARS_PER_SECOND = 40;

	/** How long the Man's remark has to itself before the line's words start, in milliseconds. */
	static final long REPLY_MS = 900;

	/** What a step through the intro led to. */
	enum Step
	{
		/** Nothing changed: the line waits for a choice, or there is nowhere to go. */
		NOTHING,
		/** The rest of the line was shown at once. */
		TYPED,
		/** Another line is being said. */
		MOVED,
		/** The intro is over. */
		END
	}

	private final List<IntroScript.Line> lines;
	private final boolean replay;
	private boolean turnBased;
	private WindowLook theme;
	private WindowAnimation animation;
	private int index;
	private long since;
	private boolean typedAll;
	private int floor;
	private int starter = -1;

	/**
	 * Starts the intro at its first line.
	 *
	 * @param script the script, with at least one line
	 * @param replay whether this is a replay
	 * @param turnBased the battle type in use now, which is preselected
	 * @param theme the theme in use now, which is preselected
	 * @param animation the animation in use now, which is preselected
	 * @param nowMs the time
	 */
	IntroFlow(IntroScript script, boolean replay, boolean turnBased, WindowLook theme, WindowAnimation animation,
		long nowMs)
	{
		this.lines = script.lines(replay);
		if (lines.isEmpty())
			throw new IllegalArgumentException("The intro has no lines");

		this.replay = replay;
		this.turnBased = turnBased;
		this.theme = theme;
		this.animation = animation;
		this.since = nowMs;
	}

	/** @return the line being said */
	IntroScript.Line line()
	{
		return lines.get(index);
	}

	/** @return when the line being said started, in milliseconds */
	long since()
	{
		return since;
	}

	/**
	 * Holds the line back, so that its words and emote start later: for a speaker still coming into view.
	 *
	 * @param untilMs when the line is to start
	 */
	void hold(long untilMs)
	{
		since = untilMs;
	}

	/** @return whether the line being said is the last */
	boolean last()
	{
		return index == lines.size() - 1;
	}

	/** @return whether this is a replay */
	boolean replay()
	{
		return replay;
	}

	/** @return how many sections there are, for the page counter */
	int sections()
	{
		return lines.get(lines.size() - 1).section();
	}

	/**
	 * Says how much of the line is on screen.
	 *
	 * @param nowMs the time
	 * @param typewriter false to show whole lines at once, as with window animations off
	 * @return the number of characters shown
	 */
	int shownChars(long nowMs, boolean typewriter)
	{
		int length = length();
		if (!typewriter || typedAll)
			return length;

		long shown = Math.max(0L, nowMs - since) * CHARS_PER_SECOND / 1000L;
		return (int) Math.min(length, shown);
	}

	/**
	 * Tells whether the whole line is on screen.
	 *
	 * @param nowMs the time
	 * @param typewriter whether the typewriter is on
	 * @return true when every character is shown
	 */
	boolean typed(long nowMs, boolean typewriter)
	{
		return shownChars(nowMs, typewriter) >= length();
	}

	/**
	 * Handles a click, Space or Enter: shows the rest of the line, otherwise says the next one. A line that asks for a
	 * choice or the starter stays until that is done.
	 *
	 * @param nowMs the time
	 * @param typewriter whether the typewriter is on
	 * @return what happened
	 */
	Step advance(long nowMs, boolean typewriter)
	{
		if (!typed(nowMs, typewriter))
		{
			typedAll = true;
			return Step.TYPED;
		}

		if (line().kind() != IntroScript.Kind.TALK)
			return Step.NOTHING;

		return next(nowMs);
	}

	/**
	 * Goes back a line. It never goes back to the starter pick or before it once a starter is picked.
	 *
	 * @param nowMs the time
	 * @return {@link Step#MOVED}, or {@link Step#NOTHING} at the first line it may show
	 */
	Step back(long nowMs)
	{
		if (index <= floor)
			return Step.NOTHING;

		show(index - 1, nowMs);
		return Step.MOVED;
	}

	/** @return whether Skip is offered: everywhere but on the starter pick itself */
	boolean canSkip()
	{
		return line().kind() != IntroScript.Kind.STARTER;
	}

	/**
	 * Handles Skip. Before the starter pick it jumps to it; after the pick, and in a replay, it ends the intro. Choices
	 * not yet confirmed are dropped.
	 *
	 * @param nowMs the time
	 * @return what happened
	 */
	Step skip(long nowMs)
	{
		if (!canSkip())
			return Step.NOTHING;

		for (int i = index + 1; i < lines.size(); i++)
		{
			if (lines.get(i).kind() == IntroScript.Kind.STARTER)
			{
				show(i, nowMs);
				return Step.MOVED;
			}
		}

		return Step.END;
	}

	/** @return the battle type picked: true for turn based */
	boolean turnBased()
	{
		return turnBased;
	}

	/** @return the theme picked */
	WindowLook theme()
	{
		return theme;
	}

	/** @return the animation picked */
	WindowAnimation animation()
	{
		return animation;
	}

	/**
	 * Picks a battle type, without writing it.
	 *
	 * @param chosen true for turn based
	 */
	void chooseTurnBased(boolean chosen)
	{
		if (line().kind() == IntroScript.Kind.BATTLE_TYPE)
			turnBased = chosen;
	}

	/**
	 * Picks a theme, without writing it.
	 *
	 * @param chosen the theme
	 */
	void chooseTheme(WindowLook chosen)
	{
		if (line().kind() == IntroScript.Kind.THEME)
			theme = chosen;
	}

	/**
	 * Picks an animation, without writing it.
	 *
	 * @param chosen the animation
	 */
	void chooseAnimation(WindowAnimation chosen)
	{
		if (line().kind() == IntroScript.Kind.ANIMATION)
			animation = chosen;
	}

	/**
	 * Picks a starter card, without taking the creature.
	 *
	 * @param card the card's place in the offer, from 0
	 */
	void chooseStarter(int card)
	{
		if (line().kind() == IntroScript.Kind.STARTER)
			starter = card;
	}

	/** @return the starter card picked, or -1 for none */
	int starter()
	{
		return starter;
	}

	/**
	 * Opens the jar on the line that waits for it.
	 *
	 * @param nowMs the time
	 * @return what happened; {@link Step#NOTHING} when the line does not wait for the jar
	 */
	Step openJar(long nowMs)
	{
		if (line().kind() != IntroScript.Kind.OPEN_JAR)
			return Step.NOTHING;

		Step step = next(nowMs);
		hold(since + IntroStage.SHAKE_MS + IntroStage.POP_MS);
		return step;
	}

	/**
	 * Confirms the choice on screen and says the next line.
	 *
	 * @param nowMs the time
	 * @return the kind of choice the caller is now to write, or null when the line asks for none
	 */
	IntroScript.Kind confirm(long nowMs)
	{
		IntroScript.Kind kind = line().kind();
		if (kind != IntroScript.Kind.BATTLE_TYPE && kind != IntroScript.Kind.THEME
			&& kind != IntroScript.Kind.ANIMATION)
			return null;

		next(nowMs);
		return kind;
	}

	/**
	 * Moves on from the starter pick once a creature is picked.
	 *
	 * @param nowMs the time
	 * @return what happened; {@link Step#NOTHING} when the line is not the starter pick
	 */
	Step starterPicked(long nowMs)
	{
		if (line().kind() != IntroScript.Kind.STARTER)
			return Step.NOTHING;

		Step step = next(nowMs);
		floor = index;
		return step;
	}

	private int length()
	{
		String text = line().text();
		return text.length();
	}

	private Step next(long nowMs)
	{
		if (index + 1 >= lines.size())
			return Step.END;

		show(index + 1, nowMs);
		return Step.MOVED;
	}

	private void show(int at, long nowMs)
	{
		index = at;
		since = line().remarks().isEmpty() ? nowMs : nowMs + REPLY_MS;
		typedAll = false;
	}
}
