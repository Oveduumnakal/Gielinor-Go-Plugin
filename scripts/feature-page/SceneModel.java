package com.oveduumnakal.gielinorgo;

import java.util.HashMap;
import java.util.Map;

import net.runelite.cache.definitions.FrameDefinition;
import net.runelite.cache.definitions.ModelDefinition;

/** A creature or piece of scenery from the cache that can be posed and lit the way the game does it. */
final class SceneModel
{
	private static final int[] LIGHT = {-30, -50, -30};
	private static final int AMBIENT = 64;
	private static final int CONTRAST = 850;
	private static final int DARKEST = 2;
	private static final int BRIGHTEST = 126;

	/** The fading group of a face that no animation fades. */
	static final int STEADY = -1;

	/** The kind of bone that makes faces more or less see-through, and how much one step of it is. */
	private static final int FADES = 5;
	private static final int FADE_STEP = 8;

	final String name;
	final int tiles;
	final int[][] corners;
	final short[] colors;
	final byte[] transparencies;
	final byte[] priorities;
	/** The model as it stands with no animation, scaled. */
	final float[][] rest;
	private final ModelDefinition source;
	private final double wide;
	private final double tall;
	private final int ambient;
	private final int contrast;
	/** How bright each corner of each face is, from the way it faces. */
	private final double[][] brightness;

	SceneModel(String name, ModelDefinition source, int tiles, double wide, double tall, int ambient, int contrast)
	{
		this.name = name;
		this.source = source;
		this.tiles = tiles;
		this.wide = wide;
		this.tall = tall;
		this.ambient = AMBIENT + ambient;
		this.contrast = CONTRAST + contrast;
		this.corners = new int[][] {source.faceIndices1, source.faceIndices2, source.faceIndices3};
		this.colors = source.faceColors;
		this.transparencies = source.faceTransparencies;
		this.priorities = source.faceRenderPriorities;
		source.computeAnimationTables();
		this.rest = scaled();
		this.brightness = light();
	}

	/** @return how many faces the model has */
	int faces()
	{
		return colors.length;
	}

	/** @return the height of the model at rest, in the game's units */
	double height()
	{
		double least = 0;
		for (float y : rest[1])
			least = Math.min(least, y);

		return -least;
	}

	/**
	 * Lights the model as the game does.
	 *
	 * @param own the colour of each face before it is lit
	 * @return the lit colour of each corner of each face
	 */
	int[][] lit(short[] own)
	{
		int[][] colours = new int[3][faces()];
		for (int face = 0; face < faces(); face++)
		{
			int plain = own[face] & 0xFFFF;
			for (int corner = 0; corner < 3; corner++)
				colours[corner][face] = plain & ~127 | (int) Math.max(DARKEST, Math.min(BRIGHTEST,
					brightness[corner][face] * (plain & 127) / 128));

			if (source.faceRenderTypes[face] != 0)
				colours[2][face] = PortraitPainter.FLAT;
		}

		return colours;
	}

	/**
	 * @param motion an animation, or null to stand still
	 * @param tick client ticks since it started
	 * @return the vertices' x, y and z in that pose
	 */
	float[][] posed(CacheModels.Motion motion, int tick)
	{
		if (motion == null)
			return rest;

		FrameDefinition frame = motion.at(tick);
		if (frame == null)
			return rest;

		synchronized (ModelDefinition.class)
		{
			return pose(frame);
		}
	}

	/**
	 * @param motion an animation, or null for none
	 * @param tick client ticks since it started
	 * @return how see-through each face is then, from 0 for solid to 255 for unseen; the caller may change it
	 */
	byte[] faded(CacheModels.Motion motion, int tick)
	{
		byte[] clear = transparencies.clone();
		FrameDefinition frame = motion == null ? null : motion.at(tick);
		for (int i = 0; frame != null && i < frame.translatorCount; i++)
		{
			int bone = frame.indexFrameIds[i];
			if (frame.framemap.types[bone] != FADES)
				continue;

			for (int group : frame.framemap.frameMaps[bone])
			{
				for (int face = 0; face < clear.length; face++)
				{
					if (source.packedTransparencyVertexGroups[face] == group)
						clear[face] = (byte) Math.max(0, Math.min(255,
							(clear[face] & 255) + frame.translator_x[i] * FADE_STEP));
				}
			}
		}

		return clear;
	}

	private float[][] pose(FrameDefinition frame)
	{
		ModelDefinition.animOffsetX = 0;
		ModelDefinition.animOffsetY = 0;
		ModelDefinition.animOffsetZ = 0;
		for (int i = 0; i < frame.translatorCount; i++)
		{
			int bone = frame.indexFrameIds[i];
			source.animate(frame.framemap.types[bone], frame.framemap.frameMaps[bone], frame.translator_x[i],
				frame.translator_y[i], frame.translator_z[i]);
		}

		float[][] posed = scaled();
		source.resetAnim();
		return posed;
	}

	private float[][] scaled()
	{
		float[][] at = new float[3][source.vertexCount];
		for (int v = 0; v < source.vertexCount; v++)
		{
			at[0][v] = (float) (source.vertexX[v] * wide);
			at[1][v] = (float) (source.vertexY[v] * tall);
			at[2][v] = (float) (source.vertexZ[v] * wide);
		}

		return at;
	}

	/** Works out how bright each corner is: by the way it faces, or by its whole face for flat ones. */
	private double[][] light()
	{
		int faces = faces();
		double[][] normals = new double[faces][];
		Map<String, double[]> shared = new HashMap<>();
		for (int face = 0; face < faces; face++)
		{
			normals[face] = normal(face);
			if (source.faceRenderTypes[face] != 0)
				continue;

			for (int[] corner : corners)
			{
				double[] sum = shared.computeIfAbsent(key(corner[face]), k -> new double[4]);
				for (int axis = 0; axis < 3; axis++)
					sum[axis] += normals[face][axis];

				sum[3]++;
			}
		}

		double strength = Math.sqrt(LIGHT[0] * LIGHT[0] + LIGHT[1] * LIGHT[1] + LIGHT[2] * LIGHT[2])
			* contrast / 65536.0;
		double[][] bright = new double[3][faces];
		for (int face = 0; face < faces; face++)
		{
			boolean flat = source.faceRenderTypes[face] != 0;
			for (int corner = 0; corner < 3; corner++)
			{
				double[] normal = flat ? normals[face] : shared.get(key(corners[corner][face]));
				double count = flat ? 1.5 : normal[3];
				bright[corner][face] = ambient + (LIGHT[0] * normal[0] + LIGHT[1] * normal[1] + LIGHT[2] * normal[2])
					/ (strength * count);
			}
		}

		return bright;
	}

	private String key(int vertex)
	{
		return source.vertexX[vertex] + "," + source.vertexY[vertex] + "," + source.vertexZ[vertex];
	}

	private double[] normal(int face)
	{
		int a = corners[0][face];
		int b = corners[1][face];
		int c = corners[2][face];
		double[] u = {rest[0][b] - rest[0][a], rest[1][b] - rest[1][a], rest[2][b] - rest[2][a]};
		double[] v = {rest[0][c] - rest[0][a], rest[1][c] - rest[1][a], rest[2][c] - rest[2][a]};
		double[] n = {u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]};
		double length = Math.max(1e-6, Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]));
		return new double[] {n[0] / length, n[1] / length, n[2] / length};
	}
}
