/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * The made-up four-beat battle the intro plays to show both battle types side by side. Both types go through the
 * same beats at the same time; only what is pressed differs. It uses no battle simulation and touches no save.
 * Holds no RuneLite types.
 */
final class BattleDemo
{
	/** How long one beat takes, in milliseconds. */
	static final long BEAT_MS = 2000;

	/** How many beats there are before the demo starts again. */
	static final int BEATS = 4;

	/** What is being pressed. */
	enum Press
	{
		/** Nothing. */
		NONE,

		/** The button that starts the battle. */
		BATTLE,

		/** The backpack, or Item. */
		HEAL,

		/** Attack, which only a turn based battle has. */
		ATTACK,

		/** The jar, or Catch. */
		JAR
	}

	/** How both sides look at one moment. */
	static final class Frame
	{
		int beat;
		Press press = Press.NONE;
		boolean controls;
		double mineHp = 0.55;
		double foeHp = 1.0;
		double mineLunge;
		double foeLunge;
		boolean foeDown;
		double jar = -1.0;
	}

	private static final double PRESS_FROM = 0.1;
	private static final double PRESS_TO = 0.4;
	private static final double LUNGE = 0.24;
	private static final String[] AUTOMATIC =
		{"1. Click Battle", "2. Heal from the bag", "3. It fights alone", "4. Click the jar"};
	private static final String[] TURN_BASED =
		{"1. Click Battle", "2. Press Item", "3. Press Attack", "4. Press Catch"};

	private BattleDemo()
	{
	}

	/**
	 * @param turnBased which battle type
	 * @param beat the beat, from 0
	 * @return the words under the panel
	 */
	static String caption(boolean turnBased, int beat)
	{
		return (turnBased ? TURN_BASED : AUTOMATIC)[beat];
	}

	/**
	 * @param highlight the id of the hit the pointer or the keys are on, or null
	 * @param turnBased the type selected now
	 * @return the place of the panel shown in colour: 0 for automatic, 1 for turn based
	 */
	static int lit(String highlight, boolean turnBased)
	{
		for (int i = 0; i < 2; i++)
		{
			if (IntroPage.optionId(i).equals(highlight))
				return i;
		}

		return turnBased ? 1 : 0;
	}

	/**
	 * @param turnBased which battle type
	 * @param ms how long the demo has run, in milliseconds
	 * @return how that panel looks
	 */
	static Frame at(boolean turnBased, long ms)
	{
		long into = Math.floorMod(ms, BEATS * BEAT_MS);
		Frame frame = new Frame();
		frame.beat = (int) (into / BEAT_MS);
		double through = (into % BEAT_MS) / (double) BEAT_MS;
		boolean pressing = through >= PRESS_FROM && through < PRESS_TO;
		frame.controls = frame.beat > 0 || through >= PRESS_TO;
		if (frame.beat == 0)
			frame.press = pressing ? Press.BATTLE : Press.NONE;
		else if (frame.beat == 1)
			heal(frame, through, pressing);
		else if (frame.beat == 2)
			fight(frame, turnBased, through, pressing);
		else
			jar(frame, turnBased, through, pressing);

		return frame;
	}

	private static void heal(Frame frame, double through, boolean pressing)
	{
		frame.press = pressing ? Press.HEAL : Press.NONE;
		if (through >= PRESS_TO)
			frame.mineHp = 0.95;

		frame.foeLunge = lunge(through, 0.6);
		if (through >= 0.6 + LUNGE / 2)
			frame.mineHp = 0.75;
	}

	private static void fight(Frame frame, boolean turnBased, double through, boolean pressing)
	{
		frame.mineHp = 0.75;
		if (turnBased)
		{
			frame.press = pressing ? Press.ATTACK : Press.NONE;
			frame.mineLunge = lunge(through, PRESS_TO);
			frame.foeLunge = lunge(through, 0.7);
			if (through >= PRESS_TO + LUNGE / 2)
				frame.foeHp = 0.45;

			if (through >= 0.7 + LUNGE / 2)
				frame.mineHp = 0.55;

			return;
		}

		frame.mineLunge = Math.max(lunge(through, 0.08), lunge(through, 0.56));
		frame.foeLunge = lunge(through, 0.32);
		if (through >= 0.2)
			frame.foeHp = 0.5;

		if (through >= 0.44)
			frame.mineHp = 0.55;

		if (through >= 0.68)
			frame.foeHp = 0.0;

		frame.foeDown = through >= 0.8;
	}

	private static void jar(Frame frame, boolean turnBased, double through, boolean pressing)
	{
		frame.mineHp = 0.55;
		frame.foeHp = turnBased ? 0.45 : 0.0;
		frame.foeDown = !turnBased;
		frame.press = pressing ? Press.JAR : Press.NONE;
		if (through >= PRESS_TO)
			frame.jar = Math.min(1.0, (through - PRESS_TO) / 0.3);
	}

	/** @return how far forward a lunge that starts at the given moment is, from 0 to 1 and back */
	private static double lunge(double through, double from)
	{
		double part = (through - from) / LUNGE;
		return part <= 0 || part >= 1 ? 0.0 : Math.sin(Math.PI * part);
	}
}
