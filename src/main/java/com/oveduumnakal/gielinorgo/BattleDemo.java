/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;

/**
 * The made-up battle the intro plays to show both battle types side by side, the way the player meets them in the
 * game: the pointer finds a wild creature, its bubbles pop out and Battle is clicked. An automatic battle then plays
 * itself while the pointer wanders off, comes back to use an item from the bubbles over the player's creature, and
 * throws a jar at the knocked-out creature. A turn based battle opens the battle box and waits: Attack, a move, then
 * Catch. This class is only the script: where the pointer is headed, what is clicked when and how both creatures
 * stand, all from a clock, so the painter can ask for any moment. It uses no battle simulation and touches no save.
 * Holds no RuneLite types.
 */
final class BattleDemo
{
	/** How long the demo runs before it starts again, in milliseconds. */
	static final long LOOP_MS = 14000;

	/** How long a click shows, in milliseconds. */
	static final long CLICK_MS = 150;

	/** How long a floating line stays, in milliseconds. */
	static final long LINE_MS = 1800;

	/** The share of health the player's creature starts with. */
	static final double MINE_HP = 0.75;

	/** When the pointer reaches the player's creature in an automatic battle; its bubbles open from here. */
	static final long LEAD_ON = 5300;

	/** When the Item bubble is clicked in an automatic battle. */
	static final long ITEM_CLICK = 6300;

	/** When the salve is clicked in an automatic battle. */
	static final long SALVE_CLICK = 7000;

	/** When the pointer leaves the player's creature in an automatic battle. */
	static final long LEAD_OFF = 7300;

	/** The places the pointer moves between; the painter works out where each one is. */
	enum Spot
	{
		/** Out of the way, as if the player went back to what they were doing. */
		REST,

		/** The wild creature's copy. */
		COPY,

		/** The red Battle bubble over the copy. */
		BATTLE_BUBBLE,

		/** The jar bubble over the copy. */
		JAR_BUBBLE,

		/** The player's own creature. */
		LEAD,

		/** The Item bubble over the player's creature. */
		ITEM_DOT,

		/** The salve in the item cluster. */
		SALVE_DOT,

		/** Attack in the battle box. */
		ATTACK_BUTTON,

		/** The second move in the battle box's move list. */
		MOVE_BUTTON,

		/** Catch in the battle box. */
		CATCH_BUTTON
	}

	/** One line floating over a creature. */
	static final class Line
	{
		final String text;
		final Tone tone;
		final boolean overFoe;
		final long age;

		private Line(String text, Tone tone, boolean overFoe, long age)
		{
			this.text = text;
			this.tone = tone;
			this.overFoe = overFoe;
			this.age = age;
		}
	}

	/** How one panel looks at one moment. */
	static final class Frame
	{
		/** The time into the loop. */
		long ms;

		/** Which caption shows. */
		int step;

		/** Where the pointer comes from. */
		Spot from = Spot.REST;

		/** Where the pointer is headed. */
		Spot to = Spot.REST;

		/** How far along the way the pointer is, eased, from 0 to 1. */
		double travel = 1.0;

		/** How long the pointer has rested on {@link #to}, or -1 while it moves. */
		long resting = -1;

		/** Whether the pointer is clicking. */
		boolean clicking;

		/** When the wild creature's bubbles started popping out, or -1 when they are away. */
		long bubblesOut = -1;

		/** When the wild creature's bubbles started going back, or -1 when they have not. */
		long bubblesBack = -1;

		/** How far the player's creature has walked toward the fight, from 0 to 1. */
		double walk;

		/** How far forward the player's creature lunges, from 0 to 1. */
		double mineLunge;

		/** How far forward the wild creature lunges, from 0 to 1. */
		double foeLunge;

		/** The share of health the player's creature has. */
		double mineHp = MINE_HP;

		/** The share of health the wild creature has. */
		double foeHp = 1.0;

		/** Whether the wild creature lies knocked out. */
		boolean foeDown;

		/** How far a thrown jar has flown, from 0 to 1, or -1 when none is in the air. */
		double jar = -1.0;

		/** How far the wild creature has gone into the jar, from 0 to 1. */
		double caught;

		/** How opaque the battle box is, from 0 to 1; only a turn based battle has one. */
		double box;

		/** Whether the battle box shows the move list. */
		boolean moves;

		/** The share of the turn's time left in the battle box. */
		double timeLeft = 1.0;

		/** The lines floating now. */
		final List<Line> lines = new ArrayList<>();
	}

	/** One stretch of the pointer's way. */
	private static final class Leg
	{
		private final long start;
		private final long end;
		private final Spot from;
		private final Spot to;

		private Leg(long start, long end, Spot from, Spot to)
		{
			this.start = start;
			this.end = end;
			this.from = from;
			this.to = to;
		}
	}

	private static final long LUNGE_MS = 400;
	private static final long TURN_MS = 10000;
	private static final long BATTLE_CLICK = 2100;
	private static final long FIRST_OPEN = 800;
	private static final long SECOND_OPEN = 9900;
	private static final long JAR_CLICK = 11100;
	private static final long WALK_OUT = 2300;
	private static final long WALK_MS = 900;
	private static final long BOX_OPEN = WALK_OUT + WALK_MS;
	private static final long BOX_SHUT = 8100;
	private static final long BOX_FADE_MS = 200;
	private static final long ATTACK_CLICK = 3700;
	private static final long MOVE_CLICK = 4500;
	private static final long SECOND_TURN = 5900;
	private static final long CATCH_CLICK = 6900;
	private static final long JAR_FLIGHT_MS = 600;
	private static final long INTO_JAR_MS = 500;
	private static final double FOE_MAX = 10;
	private static final double MINE_MAX = 24;

	private static final String[] AUTOMATIC = {
		"Hover a wild creature, then click Battle",
		"Your creature fights on its own",
		"Hover your creature to use an item",
		"It wins, and the foe is knocked out",
		"Throw a jar: twice as effective now"};

	private static final String[] TURN_BASED = {
		"Hover a wild creature, then click Battle",
		"The battle box waits for your choice",
		"Pick Attack, then a move",
		"Or throw a jar on any turn"};

	private static final long[] AUTOMATIC_STEPS = {0, 2250, 4700, 7900, 9300};
	private static final long[] TURN_BASED_STEPS = {0, 2250, ATTACK_CLICK, SECOND_TURN};

	private static final Leg[] AUTOMATIC_PATH = {
		new Leg(200, 800, Spot.REST, Spot.COPY),
		new Leg(1500, 2000, Spot.COPY, Spot.BATTLE_BUBBLE),
		new Leg(2400, 3100, Spot.BATTLE_BUBBLE, Spot.REST),
		new Leg(4700, LEAD_ON, Spot.REST, Spot.LEAD),
		new Leg(5800, 6200, Spot.LEAD, Spot.ITEM_DOT),
		new Leg(6500, 6900, Spot.ITEM_DOT, Spot.SALVE_DOT),
		new Leg(LEAD_OFF, 7900, Spot.SALVE_DOT, Spot.REST),
		new Leg(9300, SECOND_OPEN, Spot.REST, Spot.COPY),
		new Leg(10600, 11000, Spot.COPY, Spot.JAR_BUBBLE),
		new Leg(11400, 12200, Spot.JAR_BUBBLE, Spot.REST)};

	private static final Leg[] TURN_BASED_PATH = {
		new Leg(200, 800, Spot.REST, Spot.COPY),
		new Leg(1500, 2000, Spot.COPY, Spot.BATTLE_BUBBLE),
		new Leg(2500, 3500, Spot.BATTLE_BUBBLE, Spot.ATTACK_BUTTON),
		new Leg(3900, 4400, Spot.ATTACK_BUTTON, Spot.MOVE_BUTTON),
		new Leg(6000, 6700, Spot.MOVE_BUTTON, Spot.CATCH_BUTTON),
		new Leg(7200, 8000, Spot.CATCH_BUTTON, Spot.REST)};

	private static final long[] AUTOMATIC_CLICKS = {BATTLE_CLICK, ITEM_CLICK, SALVE_CLICK, JAR_CLICK};
	private static final long[] TURN_BASED_CLICKS = {BATTLE_CLICK, ATTACK_CLICK, MOVE_CLICK, CATCH_CLICK};

	private BattleDemo()
	{
	}

	/**
	 * @param turnBased which battle type
	 * @return how many captions the type has
	 */
	static int steps(boolean turnBased)
	{
		return (turnBased ? TURN_BASED : AUTOMATIC).length;
	}

	/**
	 * @param turnBased which battle type
	 * @param step the caption, from 0
	 * @return the words under the panel
	 */
	static String caption(boolean turnBased, int step)
	{
		return (turnBased ? TURN_BASED : AUTOMATIC)[step];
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
		Frame frame = new Frame();
		frame.ms = Math.floorMod(ms, LOOP_MS);
		long t = frame.ms;
		frame.step = stepAt(turnBased ? TURN_BASED_STEPS : AUTOMATIC_STEPS, t);
		pointer(frame, turnBased ? TURN_BASED_PATH : AUTOMATIC_PATH, t);
		for (long click : turnBased ? TURN_BASED_CLICKS : AUTOMATIC_CLICKS)
			frame.clicking |= t >= click && t < click + CLICK_MS;

		frame.walk = between(t, WALK_OUT, WALK_OUT + WALK_MS);
		bubbles(frame, t, FIRST_OPEN, BATTLE_CLICK + CLICK_MS);
		if (turnBased)
			turnBased(frame, t);
		else
			automatic(frame, t);

		return frame;
	}

	private static void automatic(Frame frame, long t)
	{
		if (t >= SECOND_OPEN)
			bubbles(frame, t, SECOND_OPEN, JAR_CLICK + CLICK_MS);

		frame.mineLunge = lunge(t, 3400) + lunge(t, 8000);
		frame.foeLunge = lunge(t, 4200);
		frame.foeHp = hp(t, new long[] {3600, 8200}, new double[] {1.0, 5 / FOE_MAX, 0.0});
		frame.mineHp = hp(t, new long[] {4400, SALVE_CLICK + 100}, new double[] {MINE_HP, 12 / MINE_MAX, MINE_HP});
		frame.foeDown = t >= 8400;
		if (t >= 8700)
			frame.walk = 1.0 - between(t, 8700, 9500);

		line(frame, t, 3600, "Imp uses Swipe: -5 (5/10)", Tone.GOOD, true);
		line(frame, t, 4400, "Chicken uses Peck: -6 (12/24)", Tone.BAD, false);
		line(frame, t, SALVE_CLICK + 100, "Imp is healed +6 (18/24)", Tone.GOOD, false);
		line(frame, t, 8200, "Imp uses Flame lash: -5 (0/10)", Tone.GOOD, true);
		jar(frame, t, JAR_CLICK + 100);
	}

	private static void turnBased(Frame frame, long t)
	{
		frame.box = Math.min(between(t, BOX_OPEN, BOX_OPEN + BOX_FADE_MS),
			1.0 - between(t, BOX_SHUT, BOX_SHUT + BOX_FADE_MS));
		frame.moves = t >= ATTACK_CLICK && t < MOVE_CLICK;
		long turn = t >= SECOND_TURN ? SECOND_TURN : BOX_OPEN;
		frame.timeLeft = Math.max(0.0, Math.min(1.0, 1.0 - (t - turn) / (double) TURN_MS));
		frame.mineLunge = lunge(t, 4600);
		frame.foeLunge = lunge(t, 5400);
		frame.foeHp = hp(t, new long[] {4800}, new double[] {1.0, 4 / FOE_MAX});
		frame.mineHp = hp(t, new long[] {5600}, new double[] {MINE_HP, 13 / MINE_MAX});
		if (t >= 8600)
			frame.walk = 1.0 - between(t, 8600, 9400);

		line(frame, t, 4800, "Imp uses Flame lash: -6 (4/10)", Tone.GOOD, true);
		line(frame, t, 5600, "Chicken uses Peck: -5 (13/24)", Tone.BAD, false);
		jar(frame, t, CATCH_CLICK + 100);
	}

	/** A jar leaves at the given time and flies; the creature then goes into it and the catch is told. */
	private static void jar(Frame frame, long t, long thrown)
	{
		if (t < thrown)
			return;

		long landed = thrown + JAR_FLIGHT_MS;
		frame.jar = t < landed ? (t - thrown) / (double) JAR_FLIGHT_MS : -1.0;
		frame.caught = between(t, landed, landed + INTO_JAR_MS);
		line(frame, t, landed + INTO_JAR_MS, "Caught Chicken (Lv 3)!", Tone.GOOD, true);
	}

	private static void bubbles(Frame frame, long t, long out, long back)
	{
		if (t < out)
			return;

		frame.bubblesOut = out;
		frame.bubblesBack = t >= back ? back : -1;
	}

	private static void pointer(Frame frame, Leg[] path, long t)
	{
		Spot at = Spot.REST;
		long since = 0;
		for (Leg leg : path)
		{
			if (t < leg.start)
				break;

			if (t < leg.end)
			{
				frame.from = leg.from;
				frame.to = leg.to;
				frame.travel = Easing.IN_OUT_SINE.apply((t - leg.start) / (double) (leg.end - leg.start));
				frame.resting = -1;
				return;
			}

			at = leg.to;
			since = leg.end;
		}

		frame.from = at;
		frame.to = at;
		frame.travel = 1.0;
		frame.resting = t - since;
	}

	private static void line(Frame frame, long t, long said, String text, Tone tone, boolean overFoe)
	{
		if (t >= said && t < said + LINE_MS)
			frame.lines.add(new Line(text, tone, overFoe, t - said));
	}

	/** @return the health after the hits so far: the values have one more entry than the hits */
	private static double hp(long t, long[] hits, double[] values)
	{
		int done = 0;
		while (done < hits.length && t >= hits[done])
			done++;

		return values[done];
	}

	private static int stepAt(long[] starts, long t)
	{
		int step = 0;
		while (step + 1 < starts.length && t >= starts[step + 1])
			step++;

		return step;
	}

	/** @return how far forward a lunge that starts at the given time is, from 0 to 1 and back */
	private static double lunge(long t, long from)
	{
		double part = (t - from) / (double) LUNGE_MS;
		return part <= 0 || part >= 1 ? 0.0 : Math.sin(Math.PI * part);
	}

	/** @return 0 before the start, 1 after the end, and the eased share between */
	private static double between(long t, long start, long end)
	{
		if (t <= start)
			return 0.0;

		return t >= end ? 1.0 : Easing.IN_OUT_SINE.apply((t - start) / (double) (end - start));
	}
}
