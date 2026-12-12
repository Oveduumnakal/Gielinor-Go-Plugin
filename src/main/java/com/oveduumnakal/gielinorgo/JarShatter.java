/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * A jar breaking as the creature inside breaks free: cracks that spread over the glass while it shakes, then
 * shards that fly out, fall, land on the ground around it and fade, with the cork popping off and a few drops of what
 * the jar held. Everything is worked out afresh for each moment from a fixed seed, so the same break plays the same
 * way on every frame and in a test. Places and sizes are in jar heights from the middle of the jar's base, x to the
 * right and y up, so the painter ({@link JarShatterPainter}) fits them to the jar on screen. Holds no RuneLite types.
 */
final class JarShatter
{
	/** Half the width of the jar's body, in jar heights. */
	static final double HALF_WIDTH = 42.0 / JarShapes.HEIGHT;

	/** The height of the jar's shoulder, where the glass narrows to the neck, in jar heights. */
	static final double SHOULDER = 60.0 / JarShapes.HEIGHT;

	/** How fast a falling shard gains speed, in jar heights per unit of progress squared. */
	static final double GRAVITY = 20.0;

	/** The colour of the glass shards, as 0xRRGGBB. */
	static final int GLASS = 0xE8F4FF;

	/** How far along the shattering the pieces start to fade. */
	private static final double FADE_FROM = 0.75;

	/** How long the shattering lasts, in seconds; the pieces fly by the clock. */
	static final double SECONDS = JarLanding.SHATTER_TICKS * 0.02;

	/** How fast the cork leaves the jar, in jar heights a second: high enough to rise about twice the jar's height. */
	static final double CORK_SPEED = 8.5;

	/** How long the pop of a cork lasts when the creature gets out and runs, in seconds. */
	static final double POP_SECONDS = JarLanding.POP_TICKS * 0.02;

	/** How fast a cork pops when the creature gets out and runs, in jar heights a second: about a jar's height up. */
	private static final double POP_SPEED = 4.5;

	/** The latest a popping cork may come to rest, as a share of its pop, so it is down before it fades. */
	private static final double POP_DOWN_BY = 0.72;

	/** How much smoke a popping cork gives, against a shattering jar's. */
	private static final double POP_SMOKE = 0.4;

	/** How solid the smoke is when it first puffs out, from 0 to 1; it thins from there. */
	static final double SMOKE_ALPHA = 0.45;

	/** How many glowing specks the cork leaves along its trail. */
	private static final int SPECKS = 18;

	/** How much the smoke and the specks vary from break to break, as a share either way. */
	private static final double PLENTY = 0.3;

	/** How long a speck glows, in seconds. */
	private static final double SPECK_SECONDS = 0.5;

	/** How long a puff of smoke lasts, in seconds. */
	private static final double PUFF_SECONDS = 0.6;

	/** The latest the cork may come to rest, as a share of the shattering, so it is down before the pieces fade. */
	private static final double CORK_DOWN_BY = 0.7;

	private static final int SHARDS = 18;
	private static final int DROPS = 5;
	/** The fewest lines that run out from where the glass gives. */
	private static final int RADIALS = 6;

	/** The most short steps a line takes before it stops. */
	private static final int STEPS = 8;

	/** How far round the jar's round body a crack can reach, in jar heights along the glass. */
	private static final double ROUND_REACH = HALF_WIDTH * 1.35;

	/** What a piece of the jar is. */
	enum Kind
	{
		/** A piece of glass. */
		GLASS,
		/** The cork. */
		CORK,
		/** A drop of what the jar held. */
		DROP,
		/** A puff of smoke, coloured to the jar. */
		PUFF,
		/** A small glowing speck the cork throws off as it flies, in the jar's colours. */
		SPECK
	}

	/** One piece of a broken jar at one moment. */
	static final class Piece
	{
		private final Kind kind;
		private final double[] outline;
		private final double x;
		private final double y;
		private final double turn;
		private final int color;
		private final double alpha;

		private Piece(Kind kind, double[] outline, double[] place, double turn, int color, double alpha)
		{
			this.kind = kind;
			this.outline = outline;
			this.x = place[0];
			this.y = place[1];
			this.turn = turn;
			this.color = color;
			this.alpha = alpha;
		}

		/** @return what it is */
		Kind kind()
		{
			return kind;
		}

		/** @return its corners about its middle, as x and y pairs in jar heights, before it is turned */
		double[] outline()
		{
			return outline.clone();
		}

		/** @return how far right of the middle of the base it is, in jar heights */
		double x()
		{
			return x;
		}

		/** @return how far above the base it is, in jar heights; at rest it lies a little in front or behind */
		double y()
		{
			return y;
		}

		/** @return how far it has turned, in radians */
		double turn()
		{
			return turn;
		}

		/** @return its colour as 0xRRGGBB */
		int color()
		{
			return color;
		}

		/** @return how solid it is, from 0 to 1 */
		double alpha()
		{
			return alpha;
		}
	}

	private JarShatter()
	{
	}

	/**
	 * Gives the cracks on the glass at one moment, as real glass cracks: lines that run out from where the glass
	 * gives, with small kinks and the odd branch, thinning toward their tips, and short cracks that join neighbouring
	 * lines into a web once the lines are long. The pattern is laid on the round body, so it narrows toward the jar's
	 * sides.
	 *
	 * @param progress how far the cracks have spread, from 0 to 1
	 * @param seed picks the cracks; the same seed draws the same cracks
	 * @return each crack as x, y and width triples, x and y in jar heights and the width from 1 at the start down,
	 *     nothing outside 0 to 1
	 */
	static List<double[]> cracks(double progress, long seed)
	{
		if (progress < 0 || progress > 1)
			return Collections.emptyList();

		Random random = new Random(seed * 17 + 1);
		double[] impact = {(random.nextDouble() - 0.5) * HALF_WIDTH, SHOULDER * (0.4 + 0.25 * random.nextDouble())};
		int count = RADIALS + random.nextInt(3);
		List<List<double[]>> radials = new ArrayList<>();
		List<double[]> out = new ArrayList<>();
		for (int i = 0; i < count; i++)
		{
			double heading = i * 2 * Math.PI / count + (random.nextDouble() - 0.5) * 0.6;
			double delay = random.nextDouble() * 0.25;
			List<double[]> line = walk(impact, heading, STEPS, random);
			radials.add(line);
			int shown = shown(line.size(), progress * 1.7 - delay);
			if (shown > 1)
				out.add(onGlass(line, shown, 1.0));

			for (int k = 2; k < line.size() - 2; k++)
			{
				boolean branch = random.nextDouble() < 0.12;
				double turn = (random.nextBoolean() ? 1 : -1) * (0.35 + 0.3 * random.nextDouble());
				List<double[]> twig = walk(line.get(k), heading + turn, 2 + random.nextInt(2), random);
				int grown = Math.min(twig.size(), shown - k);
				if (branch && grown > 1)
					out.add(onGlass(twig, grown, 0.5 * (1 - k / (double) STEPS)));
			}
		}

		double[] rings = {0.05 + 0.02 * random.nextDouble(), 0.11 + 0.03 * random.nextDouble(),
			0.19 + 0.03 * random.nextDouble()};
		double[] from = {0.35, 0.55, 0.75};
		for (int r = 0; r < rings.length; r++)
		{
			for (int i = 0; i < count; i++)
			{
				boolean joined = random.nextDouble() < 0.85;
				double bend = (random.nextDouble() - 0.5) * 0.012;
				double[] a = near(radials.get(i), impact, rings[r]);
				double[] b = near(radials.get((i + 1) % count), impact, rings[r]);
				if (!joined || a == null || b == null || progress < from[r])
					continue;

				double[] middle = {(a[0] + b[0]) / 2 + bend, (a[1] + b[1]) / 2 - bend};
				List<double[]> ring = new ArrayList<>();
				ring.add(a);
				ring.add(middle);
				ring.add(b);
				out.add(onGlass(ring, 3, 0.4));
			}
		}

		return out;
	}

	/** Takes short, slightly kinked steps from a point until the glass ends or the steps run out. */
	private static List<double[]> walk(double[] from, double heading, int steps, Random random)
	{
		List<double[]> line = new ArrayList<>();
		line.add(from);
		double[] at = from;
		double way = heading;
		boolean going = true;
		for (int k = 0; k < steps; k++)
		{
			boolean kink = random.nextDouble() < 0.25;
			way += (random.nextDouble() - 0.5) * (kink ? 0.8 : 0.15);
			double step = 0.032 + 0.02 * random.nextDouble();
			double[] next = {at[0] + Math.cos(way) * step, at[1] + Math.sin(way) * step};
			going = going && Math.abs(next[0]) < ROUND_REACH && next[1] > 0.04 && next[1] < SHOULDER + 0.04;
			if (going)
			{
				line.add(next);
				at = next;
			}
		}

		return line;
	}

	/** @return how many points of a line show at a growth from 0 to 1, the start always among them */
	private static int shown(int points, double grown)
	{
		return (int) Math.ceil(clamp(grown, 0, 1) * points);
	}

	/** @return the point of a line nearest a distance from the impact, or null when the line is too short */
	private static double[] near(List<double[]> line, double[] impact, double reach)
	{
		double[] best = null;
		double gap = 0.03;
		for (double[] point : line)
		{
			double off = Math.abs(Math.hypot(point[0] - impact[0], point[1] - impact[1]) - reach);
			if (off < gap)
			{
				gap = off;
				best = point;
			}
		}

		return best;
	}

	/**
	 * Lays the first points of a line on the round body, as seen from the front, with widths that thin toward its tip.
	 */
	private static double[] onGlass(List<double[]> line, int points, double width)
	{
		double[] out = new double[points * 3];
		for (int k = 0; k < points; k++)
		{
			double[] point = line.get(k);
			out[k * 3] = HALF_WIDTH * Math.sin(point[0] / HALF_WIDTH);
			out[k * 3 + 1] = point[1];
			out[k * 3 + 2] = width * (1 - 0.7 * k / (double) Math.max(1, line.size() - 1));
		}

		return out;
	}

	/**
	 * Gives every piece of the broken jar at one moment. The cork blows straight up out of the jar like a tank's turret
	 * when its shells go off: high over the creature, tumbling end over end, trailing smoke, before it falls back
	 * beside the shards. Smoke puffs out of the jar's mouth as it goes.
	 *
	 * @param type the jar that was thrown, which colours the cork and the drops
	 * @param progress how far along the shattering is, from 0 to 1
	 * @param seed picks the pieces; the same seed breaks the jar the same way
	 * @return the pieces, nothing outside 0 to 1
	 */
	static List<Piece> pieces(JarType type, double progress, long seed)
	{
		if (progress < 0 || progress > 1)
			return Collections.emptyList();

		double t = progress * SECONDS;
		double alpha = progress < FADE_FROM ? 1.0 : (1 - progress) / (1 - FADE_FROM);
		Random random = new Random(seed * 13 + 5);
		List<Piece> out = new ArrayList<>();
		for (int i = 0; i < SHARDS; i++)
		{
			double[] start = {(random.nextDouble() * 2 - 1) * HALF_WIDTH, SHOULDER * (0.1 + 0.9 * random.nextDouble())};
			double[] speed = {start[0] * 5 + (random.nextDouble() - 0.5) * 3, 2.4 + 1.6 * random.nextDouble()};
			double size = 0.06 + 0.07 * random.nextDouble();
			double spin = (random.nextDouble() - 0.5) * 14;
			Path path = new Path(start, speed, (random.nextDouble() - 0.5) * 0.3);
			out.add(path.piece(Kind.GLASS, shard(random, size), t, spin, GLASS, alpha * 0.85));
		}

		JarBurst.Layer theme = JarBurst.theme(type).get(0);
		int[] spill = theme.colors();
		for (int i = 0; i < DROPS; i++)
		{
			double[] start = {(random.nextDouble() - 0.5) * HALF_WIDTH, SHOULDER * 0.3};
			double[] speed = {(random.nextDouble() - 0.5) * 3, 1.5 + 1.5 * random.nextDouble()};
			double size = 0.025 + 0.02 * random.nextDouble();
			Path path = new Path(start, speed, (random.nextDouble() - 0.5) * 0.3);
			out.add(path.piece(Kind.DROP, square(size), t, 0, spill[i % spill.length], alpha));
		}

		double[] corkStart = {0, (JarShapes.HEIGHT - 14) / JarShapes.HEIGHT};
		double corkSpin = (random.nextBoolean() ? 1 : -1) * (9 + 4 * random.nextDouble());
		Path cork = cork(corkStart, new double[] {CORK_SPEED * 0.75, CORK_SPEED * 0.5}, new double[] {1.2, 0.6},
			CORK_DOWN_BY * SECONDS, random);
		double plenty = 1 + (random.nextDouble() * 2 - 1) * PLENTY;
		smoke(out, cork, corkStart, t, smoke(type), plenty, random);
		specks(out, cork, t, spill, plenty, random);
		out.add(cork.piece(Kind.CORK, cork(), t, corkSpin, JarShapes.cork(type).getRGB() & 0xFFFFFF, alpha));
		return out;
	}

	/**
	 * Gives the cork of a jar the creature got out of, at one moment: it pops up off the jar with a little smoke,
	 * lower than when a jar breaks, and comes down to one side, bouncing once, before it fades.
	 *
	 * @param type the jar, which colours the cork and the smoke
	 * @param progress how far along the pop is, from 0 to 1
	 * @param seed picks the pop; the same seed pops the cork the same way
	 * @return the cork and its smoke, nothing outside 0 to 1
	 */
	static List<Piece> popped(JarType type, double progress, long seed)
	{
		if (progress < 0 || progress > 1)
			return Collections.emptyList();

		double t = progress * POP_SECONDS;
		double alpha = progress < FADE_FROM ? 1.0 : (1 - progress) / (1 - FADE_FROM);
		Random random = new Random(seed * 19 + 3);
		double[] start = {0, (JarShapes.HEIGHT - 14) / JarShapes.HEIGHT};
		Path cork = cork(start, new double[] {POP_SPEED * 0.85, POP_SPEED * 0.3}, new double[] {0.5, 0.5},
			POP_DOWN_BY * POP_SECONDS, random);
		double spin = (random.nextBoolean() ? 1 : -1) * (7 + 4 * random.nextDouble());
		List<Piece> out = new ArrayList<>();
		smoke(out, cork, start, t, smoke(type), POP_SMOKE, random);
		out.add(cork.piece(Kind.CORK, cork(), t, spin, JarShapes.cork(type).getRGB() & 0xFFFFFF, alpha));
		return out;
	}

	/**
	 * Picks a cork's flight for one pop: some go higher than others, and the cork comes down half a jar's width to a
	 * jar and a half to one side or the other, half the time with a small bounce, always at rest by a given time.
	 *
	 * @param start where the cork leaves the jar
	 * @param speed the slowest it leaves upward and how much faster it may go, in jar heights a second
	 * @param hop the smallest bounce and how much bigger it may be, in jar heights a second
	 * @param last the latest it may come to rest, in seconds
	 * @param random picks the flight
	 * @return the flight
	 */
	private static Path cork(double[] start, double[] speed, double[] hop, double last, Random random)
	{
		double rise = speed[0] + speed[1] * random.nextDouble();
		double side = (random.nextBoolean() ? 1 : -1) * (0.5 + random.nextDouble()) * 2 * HALF_WIDTH;
		double ground = 0.05 + 0.1 * random.nextDouble();
		double bounce = random.nextBoolean() ? hop[0] + hop[1] * random.nextDouble() : 0;
		Path path = new Path(start, new double[] {0, rise}, ground, bounce);
		while (path.rest() > last)
		{
			rise *= 0.95;
			bounce *= 0.9;
			path = new Path(start, new double[] {0, rise}, ground, bounce);
		}

		return new Path(start, new double[] {side / path.landing, rise}, ground, bounce);
	}

	/**
	 * Gives the colour of the smoke from a jar as its cork blows: grey smoke from the plain jars, and smoke that
	 * suits what the others hold, like dark smoke from the fire jars, green gas from venom and spray from the tide.
	 *
	 * @param type the jar
	 * @return the colour, as 0xRRGGBB
	 */
	static int smoke(JarType type)
	{
		switch (type)
		{
			case BRONZE:
				return 0xD8C8B0;
			case RUNE:
				return 0xB8D0E8;
			case DRAGON:
				return 0x907870;
			case CAVE:
				return 0xB09878;
			case SWIFT:
				return 0xE0F4EA;
			case BLESSED:
				return 0xFFF0C0;
			case SLAYER:
				return 0x705058;
			case VENOM:
				return 0x90C880;
			case EMBER:
				return 0x8A7464;
			case GIANT:
				return 0xC8D8A8;
			case TIDE:
				return 0xD0F0FF;
			case ARCHER:
				return 0xDCE8CC;
			case MYSTIC:
				return 0xC4A4E4;
			default:
				return 0xD4D4D4;
		}
	}

	/** Adds glowing specks in the jar's colours that the cork throws off on its way, drifting down as they fade. */
	private static void specks(List<Piece> out, Path cork, double t, int[] colors, double plenty, Random random)
	{
		int count = (int) Math.round(SPECKS * plenty);
		for (int i = 0; i < count; i++)
		{
			double born = 0.02 + i * 0.025;
			double drift = (random.nextDouble() - 0.5) * 1.0;
			double size = 0.035 + 0.025 * random.nextDouble();
			double age = (t - born) / SPECK_SECONDS;
			if (age < 0 || age >= 1)
				continue;

			double[] from = cork.at(born);
			double[] place = {from[0] + drift * age, from[1] - 0.3 * age * age};
			out.add(new Piece(Kind.SPECK, square(size), place, 0, colors[i % colors.length], 1 - age));
		}
	}

	/** Adds the smoke that puffs from the jar's mouth and trails the cork, each puff growing as it fades. */
	private static void smoke(List<Piece> out, Path cork, double[] mouth, double t, int color, double plenty,
		Random random)
	{
		int atMouth = (int) Math.round(4 * plenty);
		int puffs = atMouth + (int) Math.round(8 * plenty);
		for (int i = 0; i < puffs; i++)
		{
			double drift = (random.nextDouble() - 0.5) * 0.5;
			double size = 0.1 + 0.05 * random.nextDouble();
			double born = i < atMouth ? 0 : 0.02 + (i - atMouth) * 0.04;
			double age = (t - born) / PUFF_SECONDS;
			if (age < 0 || age >= 1)
				continue;

			double[] from = i < atMouth ? mouth : cork.at(born);
			double[] place = {from[0] + drift * age, from[1] + 0.25 * age};
			double grown = size * (1 + 2 * age);
			out.add(new Piece(Kind.PUFF, square(grown), place, 0, color, SMOKE_ALPHA * (1 - age)));
		}
	}

	/**
	 * Where a flying piece is at each moment: it flies, falls and lands on the ground, perhaps bouncing once a little
	 * further along, then rests there and stops.
	 */
	private static final class Path
	{
		private final double[] start;
		private final double[] speed;
		private final double ground;
		private final double bounce;
		private final double landing;

		private Path(double[] start, double[] speed, double ground)
		{
			this(start, speed, ground, 0);
		}

		private Path(double[] start, double[] speed, double ground, double bounce)
		{
			this.start = start;
			this.speed = speed;
			this.ground = ground;
			this.bounce = bounce;
			double drop = start[1] - ground;
			this.landing = (speed[1] + Math.sqrt(speed[1] * speed[1] + 2 * GRAVITY * drop)) / GRAVITY;
		}

		/** @return seconds until the piece rests, after its bounce if it has one */
		private double rest()
		{
			return landing + 2 * bounce / GRAVITY;
		}

		/** @return where the piece is after some seconds, a little in front of or behind the jar once it lands */
		private double[] at(double t)
		{
			double flown = Math.min(t, landing);
			double[] place = {start[0] + speed[0] * flown, start[1] + speed[1] * flown - 0.5 * GRAVITY * flown * flown};
			if (t < landing)
				return place;

			double hop = Math.min(t, rest()) - landing;
			place[0] += 0.3 * speed[0] * hop;
			place[1] = ground + bounce * hop - 0.5 * GRAVITY * hop * hop;
			return place;
		}

		/** @return the piece after some seconds, turned while it flies and still once it rests */
		private Piece piece(Kind kind, double[] outline, double t, double spin, int color, double alpha)
		{
			return new Piece(kind, outline, at(t), spin * Math.min(t, rest()), color, alpha);
		}
	}

	private static double[] shard(Random random, double size)
	{
		int corners = 3 + random.nextInt(2);
		double[] outline = new double[corners * 2];
		for (int i = 0; i < corners; i++)
		{
			double angle = i * 2 * Math.PI / corners + (random.nextDouble() - 0.5) * 0.9;
			double reach = size * (0.5 + 0.5 * random.nextDouble());
			outline[i * 2] = Math.cos(angle) * reach;
			outline[i * 2 + 1] = Math.sin(angle) * reach;
		}

		return outline;
	}

	private static double[] square(double size)
	{
		return new double[] {-size, -size, size, -size, size, size, -size, size};
	}

	private static double[] cork()
	{
		double w = 17.0 / JarShapes.HEIGHT;
		double h = 20.0 / JarShapes.HEIGHT;
		return new double[] {-w, -h / 2, w, -h / 2, w * 0.8, h / 2, -w * 0.8, h / 2};
	}

	private static double clamp(double value, double low, double high)
	{
		return Math.max(low, Math.min(high, value));
	}
}
