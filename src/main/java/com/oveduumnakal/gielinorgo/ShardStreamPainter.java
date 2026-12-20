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
import java.util.Comparator;
import java.util.List;

/**
 * Draws the shards of a creature streaming into the jar ({@link ShardStream}) through the game's own camera, farthest
 * first so the near ones cover them. Each shard is a flat triangle in its colour, with a hairline edge of the same
 * colour so touching shards show no seam.
 */
final class ShardStreamPainter
{
	/** The width of a shard's edge, in pixels. */
	private static final float EDGE = 0.6f;

	/** A shard placed on the canvas. */
	private static final class Placed
	{
		private final Path2D.Double shape;
		private final double away;
		private final Color colour;
		private final float opacity;

		private Placed(Path2D.Double shape, double away, Color colour, float opacity)
		{
			this.shape = shape;
			this.away = away;
			this.colour = colour;
			this.opacity = opacity;
		}
	}

	private ShardStreamPainter()
	{
	}

	/**
	 * Draws shards. A shard with a corner nearer the camera than anything is drawn is left out.
	 *
	 * @param graphics the canvas
	 * @param shards the shards to draw
	 * @param camera the game's camera
	 * @return how many were drawn
	 */
	static int paint(Graphics2D graphics, List<ShardStream.Shard> shards, JarLiveView.Camera camera)
	{
		List<Placed> placed = new ArrayList<>(shards.size());
		for (ShardStream.Shard shard : shards)
		{
			if (shard.opacity() <= 0)
				continue;

			Path2D.Double shape = new Path2D.Double();
			double away = 0;
			boolean seen = true;
			for (int corner = 0; corner < 3 && seen; corner++)
			{
				double[] at = shard.corners()[corner];
				double[] screen = camera.canvas(at[0], at[1], at[2]);
				if (screen == null)
				{
					seen = false;
					continue;
				}

				if (corner == 0)
					shape.moveTo(screen[0], screen[1]);
				else
					shape.lineTo(screen[0], screen[1]);

				away += screen[2];
			}

			if (!seen)
				continue;

			shape.closePath();
			placed.add(new Placed(shape, away, new Color(shard.rgb()), (float) Math.min(1.0, shard.opacity())));
		}

		placed.sort(Comparator.comparingDouble((Placed p) -> p.away).reversed());
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setStroke(new BasicStroke(EDGE));
			for (Placed shard : placed)
			{
				g.setComposite(AlphaComposite.SrcOver.derive(shard.opacity));
				g.setColor(shard.colour);
				g.fill(shard.shape);
				if (shard.opacity >= 1f)
					g.draw(shard.shape);
			}
		}
		finally
		{
			g.dispose();
		}

		return placed.size();
	}
}
