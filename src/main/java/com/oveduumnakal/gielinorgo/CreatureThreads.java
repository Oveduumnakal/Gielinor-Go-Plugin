/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

/**
 * The pen lines on a creature while it is drawn in Sketch. They are drawn stroke by stroke as it appears, pulled along
 * themselves into a jar's mouth like threads when it is caught, flung back out when it breaks free, and rubbed out as
 * it runs off. Holds no RuneLite types.
 */
final class CreatureThreads
{
	/** How far the view may turn before the lines are picked again, in radians. */
	private static final double TURNED = Math.toRadians(8);

	private static final double PEN = 1.5;
	private static final double HALO = 2.4;
	private static final double HALO_SHOWS = 0.45;

	/** The size of a creature on the canvas, in pixels, that the pen and the threads are measured for. */
	private static final double USUAL_SIDE = 200;
	private static final double THINNEST = 0.6;
	private static final double THICKEST = 1.3;
	private static final double SAMPLE = 6;

	/** How wide a thread is on its way, as a share of the line it was. */
	private static final double THREAD = 0.7;
	private static final double DETOUR = 1.25;

	/** A stroke where it is on the canvas now. */
	private static final class Placed
	{
		private final double[][] points;
		private final double length;

		private Placed(double[][] points)
		{
			this.points = points;
			double sum = 0;
			for (int i = 1; i < points.length; i++)
				sum += Math.hypot(points[i][0] - points[i - 1][0], points[i][1] - points[i - 1][1]);

			length = sum;
		}

		private double[] at(double along)
		{
			double left = along;
			for (int i = 1; i < points.length; i++)
			{
				double step = Math.hypot(points[i][0] - points[i - 1][0], points[i][1] - points[i - 1][1]);
				if (left <= step || i == points.length - 1)
				{
					double t = step <= 0 ? 0 : Math.max(0, Math.min(1, left / step));
					return new double[] {points[i - 1][0] + (points[i][0] - points[i - 1][0]) * t,
						points[i - 1][1] + (points[i][1] - points[i - 1][1]) * t};
				}

				left -= step;
			}

			return points[0];
		}

		private void part(Path2D path, double from, double to)
		{
			if (to - from <= 0.01)
				return;

			double[] start = at(from);
			path.moveTo(start[0], start[1]);
			double passed = 0;
			for (int i = 1; i < points.length - 1; i++)
			{
				passed += Math.hypot(points[i][0] - points[i - 1][0], points[i][1] - points[i - 1][1]);
				if (passed > from && passed < to)
					path.lineTo(points[i][0], points[i][1]);
			}

			double[] end = at(to);
			path.lineTo(end[0], end[1]);
		}
	}

	private final LineArt art;
	private final CreatureSketch.Kind kind;
	private final CreatureLook look;
	private final double[] mouth;
	private List<LineArt.Stroke> strokes;
	private double tracedTurn;
	private double tracedPitch;

	/**
	 * @param art the model's lines
	 * @param kind what is being drawn
	 * @param look the colours it is drawn with
	 * @param mouth the jar's mouth in the world as x, y and height, or null when no jar has a part in it
	 */
	CreatureThreads(LineArt art, CreatureSketch.Kind kind, CreatureLook look, double[] mouth)
	{
		this.art = art;
		this.kind = kind;
		this.look = look;
		this.mouth = mouth;
	}

	/**
	 * Puts a posed model on the canvas.
	 *
	 * @param vertices its vertex x, y and z
	 * @param count how many vertices it has
	 * @param place where it stands: x, y and the height of the ground, as the game counts them
	 * @param turn which way it faces, in radians
	 * @param camera the game's camera
	 * @return each vertex as x, y and how far away it is, null for one behind the camera
	 */
	static double[][] project(float[][] vertices, int count, double[] place, double turn, JarLiveView.Camera camera)
	{
		double sin = Math.sin(turn);
		double cos = Math.cos(turn);
		double[][] canvas = new double[count][];
		for (int v = 0; v < count; v++)
		{
			double x = vertices[0][v];
			double north = vertices[2][v];
			canvas[v] = camera.canvas(place[0] + x * cos + north * sin, place[1] + north * cos - x * sin,
				place[2] + vertices[1][v]);
		}

		return canvas;
	}

	/**
	 * Paints the lines as they are now.
	 *
	 * @param graphics the canvas; its state is kept
	 * @param canvas the posed model from {@link #project}
	 * @param turn which way it faces, in radians
	 * @param camera the game's camera
	 * @param p how far the drawing has got, from 0 to 1
	 */
	void paint(Graphics2D graphics, double[][] canvas, double turn, JarLiveView.Camera camera, double p)
	{
		double shows = opacity(kind, p);
		if (shows <= 0)
			return;

		double seenFrom = turn + camera.yaw();
		if (strokes == null || Math.abs(Math.IEEEremainder(seenFrom - tracedTurn, 2 * Math.PI)) > TURNED
			|| Math.abs(camera.pitch() - tracedPitch) > TURNED)
		{
			strokes = art.trace(canvas);
			tracedTurn = seenFrom;
			tracedPitch = camera.pitch();
		}

		List<Placed> placed = new ArrayList<>(strokes.size());
		List<LineArt.Stroke> drawn = new ArrayList<>(strokes.size());
		double[] box = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
		for (LineArt.Stroke stroke : strokes)
		{
			double[][] points = points(stroke.vertices(), canvas, box);
			if (points == null)
				continue;

			placed.add(new Placed(points));
			drawn.add(stroke);
		}

		if (placed.isEmpty())
			return;

		double size = Math.max(box[2] - box[0], box[3] - box[1]) / USUAL_SIDE;
		double[] jar = mouth == null ? null : camera.canvas(mouth[0], mouth[1], mouth[2]);
		Path2D.Double lines = new Path2D.Double();
		double pulled = jar == null ? 0 : pulled(kind, p);
		double farthest = pulled > 0 ? farthest(placed, jar) : 1;
		for (int i = 0; i < placed.size(); i++)
		{
			Placed line = placed.get(i);
			int seed = drawn.get(i).vertices()[0] * 31 + drawn.get(i).vertices().length;
			if (pulled > 0)
				thread(lines, line, jar, pulled, farthest, size, seed);
			else if (kind == CreatureSketch.Kind.APPEAR)
				line.part(lines, 0, line.length * written(line.length / size, drawn.get(i).key(), seed, p));
			else if (kind == CreatureSketch.Kind.RUN)
				line.part(lines, line.length * rubbed((line.points[0][1] - box[1]) / Math.max(1, box[3] - box[1]), p),
					line.length);
			else
				line.part(lines, 0, line.length);
		}

		double pen = Math.max(THINNEST, Math.min(THICKEST, size) * (pulled > 0 ? THREAD : 1));
		ink(graphics, lines, PEN * pen, HALO * Math.min(1, pen), shows, look);
	}

	/**
	 * Draws lines in ink with a thin halo, so they are read over any ground.
	 *
	 * @param graphics the graphics; its state is kept
	 * @param lines the lines
	 * @param width how wide, in pixels
	 * @param halo how much wider the halo is, in pixels
	 * @param shows how much of them shows, from 0 to 1
	 * @param look their colours
	 */
	static void ink(Graphics2D graphics, Path2D lines, double width, double halo, double shows,
		CreatureLook look)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			stroke(g, lines, width + halo, shows * HALO_SHOWS, look.halo());
			stroke(g, lines, width, shows, look.ink());
		}
		finally
		{
			g.dispose();
		}
	}

	private static void stroke(Graphics2D g, Path2D lines, double width, double shows, Color colour)
	{
		g.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, Math.min(1, shows))));
		g.setColor(colour);
		g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_BEVEL));
		g.draw(lines);
	}

	private static double[][] points(int[] vertices, double[][] canvas, double[] box)
	{
		double[][] points = new double[vertices.length][];
		for (int i = 0; i < vertices.length; i++)
		{
			points[i] = vertices[i] < canvas.length ? canvas[vertices[i]] : null;
			if (points[i] == null)
				return null;
		}

		for (double[] point : points)
		{
			box[0] = Math.min(box[0], point[0]);
			box[1] = Math.min(box[1], point[1]);
			box[2] = Math.max(box[2], point[0]);
			box[3] = Math.max(box[3], point[1]);
		}

		return points;
	}

	/**
	 * @param kind what is being drawn
	 * @param p how far the drawing has got, from 0 to 1
	 * @return how much of the lines shows, from 0 to 1
	 */
	static double opacity(CreatureSketch.Kind kind, double p)
	{
		switch (kind)
		{
			case APPEAR:
				return 1.0 - CreatureSketch.ramp(p, 0.82, 1.0);
			case FREE:
				return 1.0 - CreatureSketch.ramp(p, 0.8, 1.0);
			default:
				return CreatureSketch.ramp(p, 0.0, 0.12);
		}
	}

	/**
	 * @param kind what is being drawn
	 * @param p how far the drawing has got, from 0 to 1
	 * @return how far the threads are pulled into the jar, from 0 for all in place to 1 for all in it
	 */
	static double pulled(CreatureSketch.Kind kind, double p)
	{
		if (kind == CreatureSketch.Kind.CATCH)
			return CreatureSketch.ramp(p, 0.2, 1.0);

		return kind == CreatureSketch.Kind.FREE ? 1.0 - CreatureSketch.ramp(p, 0.0, 0.62) : 0.0;
	}

	private static double written(double length, double key, int seed, double p)
	{
		double takes = Math.min(0.45, 0.12 + length / 500);
		double starts = (key * 0.85 + 0.15 * random(seed, 3)) * (1.0 - takes);
		return CreatureSketch.ramp(CreatureSketch.ramp(p, 0.05, 0.66), starts, starts + takes);
	}

	private static double rubbed(double down, double p)
	{
		double starts = Math.max(0, Math.min(1, down)) * 0.65;
		return CreatureSketch.ramp(CreatureSketch.ramp(p, 0.42, 1.0), starts, starts + 0.35);
	}

	private static double farthest(List<Placed> placed, double[] jar)
	{
		double farthest = 1;
		for (Placed line : placed)
		{
			double[] start = line.points[0];
			double[] end = line.points[line.points.length - 1];
			farthest = Math.max(farthest, Math.min(Math.hypot(start[0] - jar[0], start[1] - jar[1]),
				Math.hypot(end[0] - jar[0], end[1] - jar[1])));
		}

		return farthest;
	}

	/** Adds a stroke that slides along itself, out of the end nearest the jar and over a curve into its mouth. */
	private static void thread(Path2D path, Placed line, double[] jar, double pulled, double farthest, double size,
		int seed)
	{
		double[] start = line.points[0];
		double[] end = line.points[line.points.length - 1];
		boolean back = Math.hypot(start[0] - jar[0], start[1] - jar[1]) < Math.hypot(end[0] - jar[0], end[1] - jar[1]);
		double[] near = back ? start : end;
		double away = Math.hypot(near[0] - jar[0], near[1] - jar[1]);
		double starts = 0.5 * away / farthest + 0.12 * random(seed, 5);
		double flown = CreatureSketch.ramp(pulled, starts, starts + 0.38);
		if (flown >= 1.0)
			return;

		double bendX = (near[0] + jar[0]) / 2 + (random(seed, 7) - 0.5) * 50 * size;
		double bendY = Math.min(near[1], jar[1]) - (20 + 70 * random(seed, 6)) * size;
		double way = Math.max(1, away * DETOUR);
		double slid = flown * flown * (3 - 2 * flown) * (way + line.length);
		int samples = Math.max(4, (int) Math.ceil(line.length / SAMPLE));
		for (int i = 0; i <= samples; i++)
		{
			double along = slid + line.length * i / samples;
			double x;
			double y;
			if (along <= line.length)
			{
				double[] on = line.at(back ? line.length - along : along);
				x = on[0];
				y = on[1];
			}
			else
			{
				double t = Math.min(1, (along - line.length) / way);
				double u = 1 - t;
				x = u * u * near[0] + 2 * u * t * bendX + t * t * jar[0];
				y = u * u * near[1] + 2 * u * t * bendY + t * t * jar[1];
			}

			if (i == 0)
				path.moveTo(x, y);
			else
				path.lineTo(x, y);

			if (along >= line.length + way)
				return;
		}
	}

	/** @return a number from 0 to 1 that is always the same for the same seed and salt */
	private static double random(int seed, int salt)
	{
		long mixed = (seed * 0x9E3779B97F4A7C15L + salt) * 0xBF58476D1CE4E5B9L;
		mixed ^= mixed >>> 31;
		mixed *= 0x94D049BB133111EBL;
		return (mixed >>> 40) / (double) (1 << 24);
	}
}
