package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/** Paints a patch of ground with scenery and creatures on it, seen through a camera like the game's. */
final class ScenePainter
{
	/** How many samples a pixel has along each side. */
	private static final int SAMPLES = 2;
	/** How far apart the corners of the ground are, in the game's units: one tile. */
	private static final double TILE = 128;
	private static final double PITCH = Math.toRadians(24);
	private static final int TILES_ASIDE = 14;
	private static final int TILES_NEAR = 6;
	private static final int TILES_FAR = 26;
	private static final double PRIORITY_STEP = 0.35;
	private static final Map<Integer, float[]> COLOURS = new HashMap<>();

	/** The colours of a patch of ground and of the haze behind it. */
	enum Ground
	{
		/** Meadow with worn patches. */
		GRASS(0x4B5A1B, 0x6F7C2E, 0x7D6838, 0x8FA9B8),
		/** Pale desert sand. */
		SAND(0xB9A169, 0xD2BD86, 0xA08A56, 0xC9CFC6),
		/** Dark ground of the Wilderness. */
		ASH(0x3A332C, 0x4F453A, 0x2B2724, 0x5B5450),
		/** Snow with bare stone. */
		SNOW(0xC3CDD6, 0xE4EAEE, 0x93A0AA, 0xB9C7D3);

		private final int one;
		private final int other;
		private final int patch;
		private final int haze;

		Ground(int one, int other, int patch, int haze)
		{
			this.one = one;
			this.other = other;
			this.patch = patch;
			this.haze = haze;
		}
	}

	final int width;
	final int height;
	final JarLiveView.Camera camera;
	private final JarLiveView.Camera fine;
	private final int across;
	private final int down;
	private final int[] backdrop;
	private final float[] backdropDepth;
	private final int[] pixels;
	private final float[] depth;

	/**
	 * @param width the picture's width
	 * @param height the picture's height
	 * @param ground what the ground looks like
	 * @param away how far the camera is from the middle of the scene, in the game's units
	 * @param raised how far above the ground the camera looks, in the game's units
	 */
	ScenePainter(int width, int height, Ground ground, double away, double raised)
	{
		this.width = width;
		this.height = height;
		double[] at = {0, -away * Math.cos(PITCH), -away * Math.sin(PITCH) - raised};
		double zoom = width * 1.02;
		camera = new JarLiveView.Camera(at, 0, PITCH, zoom, width / 2.0, height * 0.55);
		fine = new JarLiveView.Camera(at, 0, PITCH, zoom * SAMPLES, width * SAMPLES / 2.0, height * 0.55 * SAMPLES);
		across = width * SAMPLES;
		down = height * SAMPLES;
		pixels = new int[across * down];
		depth = new float[across * down];
		for (int y = 0; y < down; y++)
			Arrays.fill(pixels, y * across, (y + 1) * across, mix(ground.haze, 0xFFFFFF, 0.25 - 0.4 * y / down));

		Arrays.fill(depth, Float.MAX_VALUE);
		lay(ground);
		backdrop = pixels.clone();
		backdropDepth = depth.clone();
	}

	private static double random(long i, int salt)
	{
		return new SplittableRandom(i * 0x9E3779B97F4A7C15L + salt * 7919L).nextDouble();
	}

	private static double noise(double x, double y, int salt)
	{
		int left = (int) Math.floor(x);
		int top = (int) Math.floor(y);
		double u = Easing.IN_OUT_SINE.apply(x - left);
		double v = Easing.IN_OUT_SINE.apply(y - top);
		double[] at = new double[4];
		for (int i = 0; i < at.length; i++)
			at[i] = random((left + i % 2) * 73856093L ^ (top + i / 2) * 19349663L, salt);

		return (at[0] * (1 - u) + at[1] * u) * (1 - v) + (at[2] * (1 - u) + at[3] * u) * v;
	}

	static int mix(int from, int to, double share)
	{
		double part = Math.max(0, Math.min(1, share));
		int mixed = 0;
		for (int shift = 0; shift < 24; shift += 8)
			mixed |= (int) Math.round((from >> shift & 255) + ((to >> shift & 255) - (from >> shift & 255)) * part)
				<< shift;

		return mixed;
	}

	/** Lays the ground tile by tile, each corner with a height and a colour of its own as in the game. */
	private void lay(Ground ground)
	{
		for (int north = TILES_FAR; north >= -TILES_NEAR; north--)
		{
			for (int east = -TILES_ASIDE; east < TILES_ASIDE; east++)
			{
				double[][] at = new double[4][];
				float[][] rgb = new float[4][];
				for (int i = 0; i < 4; i++)
				{
					int x = east + i % 2;
					int y = north + i / 2;
					double rough = noise(x * 0.45 + 9, y * 0.45 + 3, 2);
					int colour = mix(ground.one, ground.other, rough);
					colour = mix(colour, ground.patch, (noise(x * 0.3 + 70, y * 0.3 + 40, 1) - 0.58) * 6);
					colour = mix(colour, 0, 0.22 * noise(x * 0.9 + 30, y * 0.9, 7));
					colour = mix(colour, ground.haze, (y * TILE - 700) / 2400);
					double far = Math.max(0, y - 3) + Math.max(0, Math.abs(x) - 5) * 0.5;
					double hill = Math.min(1, far / 6) * noise(x * 0.35, y * 0.35 + 50, 4) * 110;
					at[i] = fine.canvas(x * TILE - TILE / 2, y * TILE - TILE / 2, -hill);
					rgb[i] = new Color(colour).getRGBColorComponents(null);
				}

				if (at[0] == null || at[1] == null || at[2] == null || at[3] == null)
					continue;

				fill(new double[][] {at[0], at[1], at[2]}, new float[][] {rgb[0], rgb[1], rgb[2]}, 1, 0, false);
				fill(new double[][] {at[1], at[3], at[2]}, new float[][] {rgb[1], rgb[3], rgb[2]}, 1, 0, false);
			}
		}
	}

	/** Puts a model into the backdrop, where it stays in every picture. */
	void plant(SceneModel model, double east, double north, double turn)
	{
		System.arraycopy(backdrop, 0, pixels, 0, pixels.length);
		System.arraycopy(backdropDepth, 0, depth, 0, depth.length);
		add(model, model.rest, model.lit(model.colors), model.transparencies, new double[] {east, north, 0}, turn);
		System.arraycopy(pixels, 0, backdrop, 0, pixels.length);
		System.arraycopy(depth, 0, backdropDepth, 0, depth.length);
	}

	/** Starts a new picture with only the backdrop in it. */
	void clear()
	{
		System.arraycopy(backdrop, 0, pixels, 0, pixels.length);
		System.arraycopy(backdropDepth, 0, depth, 0, depth.length);
	}

	/**
	 * Adds a posed model to the picture.
	 *
	 * @param model the model
	 * @param vertices its vertices in the pose
	 * @param lit the lit colours of its faces' corners
	 * @param transparencies for each face, 0 for solid up to 255 for unseen
	 * @param place where it stands: east, north and how far down
	 * @param turn which way it faces, in radians; 0 is south
	 */
	void add(SceneModel model, float[][] vertices, int[][] lit, byte[] transparencies, double[] place, double turn)
	{
		double[][] canvas = CreatureThreads.project(vertices, vertices[0].length, place, turn, fine);
		List<double[]> clear = new ArrayList<>();
		for (int face = 0; face < model.faces(); face++)
		{
			double[][] at = {canvas[model.corners[0][face]], canvas[model.corners[1][face]],
				canvas[model.corners[2][face]]};
			double opacity = 1 - (transparencies[face] & 255) / 255.0;
			if (at[0] == null || at[1] == null || at[2] == null || opacity <= 0 || area(at) >= 0
				|| lit[2][face] == PortraitPainter.HIDDEN)
				continue;

			if (opacity < 1)
				clear.add(new double[] {face, at[0][2] + at[1][2] + at[2][2]});
			else
				fill(at, colours(lit, face), 1, model.priorities[face] * PRIORITY_STEP, true);
		}

		clear.sort(Comparator.comparingDouble((double[] each) -> each[1]).reversed());
		for (double[] each : clear)
		{
			int face = (int) each[0];
			double[][] at = {canvas[model.corners[0][face]], canvas[model.corners[1][face]],
				canvas[model.corners[2][face]]};
			fill(at, colours(lit, face), (float) (1 - (transparencies[face] & 255) / 255.0),
				1 + model.priorities[face] * PRIORITY_STEP, true);
		}
	}

	private static float[][] colours(int[][] lit, int face)
	{
		boolean flat = lit[2][face] == PortraitPainter.FLAT;
		return new float[][] {colour(lit[0][face]), colour(lit[flat ? 0 : 1][face]), colour(lit[flat ? 0 : 2][face])};
	}

	private static synchronized float[] colour(int packed)
	{
		return COLOURS.computeIfAbsent(packed, key -> PortraitPainter.color(key).getRGBColorComponents(null));
	}

	private static double area(double[][] at)
	{
		return (at[1][0] - at[0][0]) * (at[2][1] - at[0][1]) - (at[1][1] - at[0][1]) * (at[2][0] - at[0][0]);
	}

	private void fill(double[][] at, float[][] rgb, float opacity, double nearer, boolean cull)
	{
		double area = area(at);
		if (area == 0 || cull && area > 0)
			return;

		int left = (int) Math.max(0, Math.floor(Math.min(at[0][0], Math.min(at[1][0], at[2][0]))));
		int right = (int) Math.min(across - 1, Math.ceil(Math.max(at[0][0], Math.max(at[1][0], at[2][0]))));
		int top = (int) Math.max(0, Math.floor(Math.min(at[0][1], Math.min(at[1][1], at[2][1]))));
		int bottom = (int) Math.min(down - 1, Math.ceil(Math.max(at[0][1], Math.max(at[1][1], at[2][1]))));
		for (int y = top; y <= bottom; y++)
		{
			for (int x = left; x <= right; x++)
			{
				double px = x + 0.5;
				double py = y + 0.5;
				double a = ((at[1][0] - px) * (at[2][1] - py) - (at[1][1] - py) * (at[2][0] - px)) / area;
				double b = ((at[2][0] - px) * (at[0][1] - py) - (at[2][1] - py) * (at[0][0] - px)) / area;
				double c = 1 - a - b;
				if (a < 0 || b < 0 || c < 0)
					continue;

				float away = (float) (a * at[0][2] + b * at[1][2] + c * at[2][2] - nearer);
				int index = y * across + x;
				if (away >= depth[index])
					continue;

				int mixed = 0;
				for (int channel = 0; channel < 3; channel++)
				{
					double own = 255 * (a * rgb[0][channel] + b * rgb[1][channel] + c * rgb[2][channel]);
					int behind = pixels[index] >> (16 - 8 * channel) & 255;
					mixed = mixed << 8 | (int) Math.max(0, Math.min(255, own * opacity + behind * (1 - opacity)));
				}

				pixels[index] = mixed;
				if (opacity >= 1)
					depth[index] = away;
			}
		}
	}

	/** @return the picture as it is now, for the plugin's own effects to be painted over */
	BufferedImage picture()
	{
		BufferedImage large = new BufferedImage(across, down, BufferedImage.TYPE_INT_RGB);
		DataBufferInt buffer = (DataBufferInt) large.getRaster().getDataBuffer();
		System.arraycopy(pixels, 0, buffer.getData(), 0, pixels.length);
		BufferedImage small = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = small.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(large, 0, 0, width, height, null);
		g.dispose();
		return small;
	}
}
