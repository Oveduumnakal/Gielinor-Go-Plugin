/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The small burst that pops out of a jar when a creature is caught, themed to the jar that was thrown: sparks in a tier
 * jar's metal, embers from an Ember jar, a splash from a Tide jar, and so on, with a gold burst on top for a gilded
 * creature. Every particle is worked out afresh for each moment from a fixed seed, so the same burst plays the same way
 * on every frame and in a test. Places and sizes are in jar heights from the jar's mouth, x to the right and y up, so
 * the painter ({@link JarBurstPainter}) scales them to the jar on screen. Holds no RuneLite types.
 */
final class JarBurst
{
	/** How a particle is drawn. */
	enum Shape
	{
		/** A four-pointed star. */
		SPARK,
		/** A round glow with a soft halo. */
		GLOW,
		/** A ring with a highlight. */
		BUBBLE,
		/** A short line along the way it moves. */
		STREAK,
		/** A small spinning chip of stone. */
		CHIP,
		/** A soft cloud that grows as it fades. */
		PUFF,
		/** A line from the mouth outward that grows. */
		RAY,
		/** A drop drawn long along the way it moves. */
		DROP,
		/** A leaf that spins and sways. */
		LEAF,
		/** A long, thin feather that spins and sways. */
		FEATHER
	}

	/** One particle at one moment. */
	static final class Particle
	{
		private final Shape shape;
		private final double x;
		private final double y;
		private final double size;
		private final double angle;
		private final double length;
		private final int color;
		private final double alpha;

		private Particle(Shape shape, double[] place, double size, double angle, double length, int color,
			double alpha)
		{
			this.shape = shape;
			this.x = place[0];
			this.y = place[1];
			this.size = size;
			this.angle = angle;
			this.length = length;
			this.color = color;
			this.alpha = alpha;
		}

		/** @return how it is drawn */
		Shape shape()
		{
			return shape;
		}

		/** @return how far right of the mouth it is, in jar heights */
		double x()
		{
			return x;
		}

		/** @return how far above the mouth it is, in jar heights */
		double y()
		{
			return y;
		}

		/** @return how big it is, in jar heights */
		double size()
		{
			return size;
		}

		/** @return the way it points, in radians from the right, counted toward up */
		double angle()
		{
			return angle;
		}

		/** @return for a ray, how far out from the mouth it reaches, in jar heights; else 0 */
		double length()
		{
			return length;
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

	/** One set of alike particles in a burst. */
	static final class Layer
	{
		private final Shape shape;
		private final int[] colors;
		private final int count;
		private final double speed;
		private final double gravity;
		private final double aim;
		private final double spread;
		private final double size;
		private final double life;
		private final double sway;
		private final double swirl;

		private Layer(Builder b)
		{
			this.shape = b.shape;
			this.colors = b.colors;
			this.count = b.count;
			this.speed = b.speed;
			this.gravity = b.gravity;
			this.aim = b.aim;
			this.spread = b.spread;
			this.size = b.size;
			this.life = b.life;
			this.sway = b.sway;
			this.swirl = b.swirl;
		}

		/** @return how its particles are drawn */
		Shape shape()
		{
			return shape;
		}

		/** @return how many particles it has */
		int count()
		{
			return count;
		}

		/** @return the colours its particles are picked from, as 0xRRGGBB */
		int[] colors()
		{
			return colors.clone();
		}
	}

	/** Puts a {@link Layer} together one setting at a time. */
	private static final class Builder
	{
		private final Shape shape;
		private final int[] colors;
		private int count = 12;
		private double speed = 1.5;
		private double gravity = 1.2;
		private double aim = Math.PI / 2;
		private double spread = 1.2;
		private double size = 0.14;
		private double life = 1.0;
		private double sway;
		private double swirl;

		private Builder(Shape shape, int... colors)
		{
			this.shape = shape;
			this.colors = colors;
		}

		private Builder count(int value)
		{
			count = value;
			return this;
		}

		private Builder speed(double value)
		{
			speed = value;
			return this;
		}

		private Builder gravity(double value)
		{
			gravity = value;
			return this;
		}

		private Builder aim(double value)
		{
			aim = value;
			return this;
		}

		private Builder spread(double value)
		{
			spread = value;
			return this;
		}

		private Builder size(double value)
		{
			size = value;
			return this;
		}

		private Builder life(double value)
		{
			life = value;
			return this;
		}

		private Builder sway(double value)
		{
			sway = value;
			return this;
		}

		private Builder swirl(double value)
		{
			swirl = value;
			return this;
		}

		private Layer build()
		{
			return new Layer(this);
		}
	}

	/** All the way round. */
	private static final double ROUND = Math.PI;

	/** The quick white pop every burst opens with. */
	private static final Layer FLASH = new Builder(Shape.PUFF, 0xFFFFFF).count(1).speed(0).gravity(0).spread(0)
		.size(0.7).life(0.3)
		.build();

	/** The gold burst a gilded creature adds. */
	private static final Layer GOLD = new Builder(Shape.SPARK, 0xFFD700, 0xFFF3A0, 0xFFFFFF).count(16).speed(1.9)
		.gravity(0.8).spread(ROUND).size(0.16)
		.build();

	private static final Map<JarType, List<Layer>> THEMES = themes();

	private JarBurst()
	{
	}

	/**
	 * Gives the layers of a jar's burst, without the opening pop or the gold.
	 *
	 * @param type the jar that was thrown
	 * @return its themed layers
	 */
	static List<Layer> theme(JarType type)
	{
		return THEMES.get(type);
	}

	/**
	 * Works out every particle of a burst at one moment.
	 *
	 * @param type the jar that was thrown
	 * @param gilded whether the creature caught is gilded, which adds a gold burst
	 * @param progress how far along the burst is, from 0 to 1
	 * @param seed picks the particles; the same seed plays the same burst
	 * @return the particles still to be seen, nothing outside 0 to 1
	 */
	static List<Particle> at(JarType type, boolean gilded, double progress, long seed)
	{
		if (progress < 0 || progress > 1)
			return Collections.emptyList();

		List<Layer> layers = new ArrayList<>();
		layers.add(FLASH);
		layers.addAll(theme(type));
		if (gilded)
			layers.add(GOLD);

		List<Particle> out = new ArrayList<>();
		for (int i = 0; i < layers.size(); i++)
			add(out, layers.get(i), progress, new Random(seed * 31 + i));

		return out;
	}

	private static void add(List<Particle> out, Layer layer, double t, Random random)
	{
		for (int i = 0; i < layer.count; i++)
		{
			double heading = layer.aim + (random.nextDouble() * 2 - 1) * layer.spread;
			double speed = layer.speed * (0.55 + 0.45 * random.nextDouble());
			double life = layer.life * (0.7 + 0.3 * random.nextDouble());
			double scale = layer.size * (0.7 + 0.6 * random.nextDouble());
			double phase = random.nextDouble() * 2 * Math.PI;
			int color = layer.colors[random.nextInt(layer.colors.length)];
			if (t >= life)
				continue;

			double age = t / life;
			double out1 = 1 - (1 - age) * (1 - age);
			double[] place = {Math.cos(heading) * speed * out1 * life,
				Math.sin(heading) * speed * out1 * life - 0.5 * layer.gravity * t * t};
			place[0] += layer.sway * Math.sin(age * 3 * Math.PI + phase);
			if (layer.swirl != 0)
				place = turned(place, layer.swirl * age);

			double vx = Math.cos(heading) * speed * (1 - age) * 2;
			double vy = Math.sin(heading) * speed * (1 - age) * 2 - layer.gravity * t;
			double angle = spins(layer.shape) ? phase + age * 4 * Math.PI : Math.atan2(vy, vx);
			double size = layer.shape == Shape.PUFF ? scale * (0.6 + 0.8 * age) : scale * (1 - 0.5 * age);
			double length = layer.shape == Shape.RAY ? speed * out1 * life : 0;
			double alpha = layer.shape == Shape.PUFF ? 0.55 * (1 - age) : 1 - age * age;
			out.add(new Particle(layer.shape, place, size, angle, length, color, alpha));
		}
	}

	private static boolean spins(Shape shape)
	{
		return shape == Shape.CHIP || shape == Shape.LEAF || shape == Shape.FEATHER || shape == Shape.SPARK;
	}

	private static double[] turned(double[] place, double by)
	{
		return new double[] {place[0] * Math.cos(by) - place[1] * Math.sin(by),
			place[0] * Math.sin(by) + place[1] * Math.cos(by)};
	}

	private static Map<JarType, List<Layer>> themes()
	{
		Map<JarType, List<Layer>> map = new EnumMap<>(JarType.class);
		map.put(JarType.BRONZE, layers(sparks(0xC08C45, 0xFFD27A, 0xFFF6DA)));
		map.put(JarType.IRON, layers(sparks(0x7F7F7F, 0xC9CDD2, 0xFFFFFF)));
		map.put(JarType.RUNE, layers(sparks(0x3C91C5, 0x8FD3FF, 0xE6F7FF)));
		map.put(JarType.DRAGON, layers(sparks(0xC42A28, 0xFF6A2B, 0xFFD27A),
			new Builder(Shape.GLOW, 0xFF8A3D, 0xFFC15E).count(8).speed(0.6).gravity(-0.6).spread(0.5).size(0.22)
				.build()));
		map.put(JarType.CAVE, layers(
			new Builder(Shape.CHIP, 0x585353, 0x8A7F72, 0x6E6259).speed(1.2).gravity(3).spread(1.1).size(0.12)
				.build(),
			new Builder(Shape.PUFF, 0x9C9086, 0xB8ADA2).count(6).speed(0.5).gravity(-0.2).spread(1.4).size(0.35)
				.build()));
		map.put(JarType.SWIFT, layers(new Builder(Shape.STREAK, 0xFFFFFF, 0xDDE8F0, 0xB9CCDA).speed(2.4).gravity(0)
			.spread(ROUND).size(0.05).life(0.6)
			.build()));
		map.put(JarType.BLESSED, layers(
			new Builder(Shape.RAY, 0xFFF4C2, 0xFFFFFF, 0xFFE08A).count(10).speed(1.6).gravity(0).spread(ROUND)
				.size(0.05).life(0.8).build(),
			new Builder(Shape.SPARK, 0xFFE08A, 0xFFFFFF).count(8).speed(1.0).gravity(-0.3).spread(ROUND)
				.build()));
		map.put(JarType.SLAYER, layers(sparks(0x8B1A1A, 0xC23B3B, 0x3A0D0D)));
		map.put(JarType.VENOM, layers(new Builder(Shape.BUBBLE, 0x2F6B2C, 0x7BD36B, 0xB6F0A0).count(10).speed(0.7)
			.gravity(-1.0).spread(0.9).sway(0.25)
			.build()));
		map.put(JarType.EMBER, layers(new Builder(Shape.GLOW, 0xE8590C, 0xFFB347, 0xFFE08A).count(14).speed(0.9)
			.gravity(-1.2).spread(0.9).sway(0.2).size(0.09)
			.build()));
		map.put(JarType.GIANT, layers(new Builder(Shape.LEAF, 0x4E8A3A, 0x6FA84F, 0x6B5235, 0x9C7A4E).speed(1.3)
			.gravity(1.6).sway(0.3).size(0.16)
			.build()));
		map.put(JarType.TIDE, layers(new Builder(Shape.DROP, 0x7EB2D7, 0xCFE9FF, 0xFFFFFF).count(16).speed(1.9)
			.gravity(4).spread(0.6).size(0.09)
			.build()));
		map.put(JarType.STAB, layers(new Builder(Shape.SPARK, 0xC0C7CE, 0xFFFFFF).count(10).speed(2.0).gravity(0.4)
			.spread(0.2).build()));
		map.put(JarType.SLASH, layers(new Builder(Shape.STREAK, 0xC0C7CE, 0xFFFFFF, 0xE6E9EC).speed(2.0).gravity(0.4)
			.aim(Math.PI / 4).spread(0.35).size(0.05).life(0.7)
			.build()));
		map.put(JarType.CRUSH, layers(
			new Builder(Shape.SPARK, 0xC0C7CE, 0xFFFFFF).count(14).speed(1.4).gravity(0.6).spread(ROUND).build(),
			new Builder(Shape.PUFF, 0xB8B0A8).count(4).speed(0.3).gravity(0).spread(ROUND).size(0.3)
				.build()));
		map.put(JarType.ARCHER, layers(new Builder(Shape.FEATHER, 0x61B03B, 0xA6D96A, 0xE8F5D6).count(10).speed(1.2)
			.gravity(0.9).sway(0.35).size(0.18)
			.build()));
		map.put(JarType.MYSTIC, layers(new Builder(Shape.SPARK, 0x0E61C6, 0x9B59D0, 0xE0B3FF, 0xFFFFFF).count(16)
			.speed(1.3).gravity(-0.2).spread(ROUND).swirl(1.6)
			.build()));
		return map;
	}

	private static Layer sparks(int... colors)
	{
		return new Builder(Shape.SPARK, colors).count(14)
			.build();
	}

	private static List<Layer> layers(Layer... layers)
	{
		List<Layer> list = new ArrayList<>();
		Collections.addAll(list, layers);
		return Collections.unmodifiableList(list);
	}
}
