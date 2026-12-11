/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A still square of each species' home biome, blurred and dimmed, which goes behind its portrait in the party views
 * and Storage. Painting asks and never waits: a biome's picture is read on the executor the first time it is wanted,
 * and until then there is none. Holds no RuneLite types.
 */
final class BiomeStills
{
	/** The side of a kept picture, in pixels. */
	static final int SIDE = 96;

	/** How many blocks of colour across a picture is reduced to, which is what blurs it. */
	private static final int BLOCKS = 8;

	/** Darkens the picture so the creature stands out from it. */
	private static final Color SHADE = new Color(14, 14, 14, 138);

	private static final Logger log = LoggerFactory.getLogger(BiomeStills.class);

	/** Reads one biome's whole picture. */
	interface Loader
	{
		/**
		 * @param biome the biome's folder name
		 * @return the picture
		 * @throws IOException when it cannot be read
		 */
		BufferedImage load(String biome) throws IOException;
	}

	private final BiomeTable biomes;
	private final Executor executor;
	private final Loader loader;
	private final BooleanSupplier enabled;
	private final Map<String, BufferedImage> ready = new ConcurrentHashMap<>();
	private final Set<String> asked = ConcurrentHashMap.newKeySet();

	/**
	 * Creates the pictures, with none read yet.
	 *
	 * @param biomes which biome each species lives in
	 * @param executor where files are read; not the game thread
	 * @param loader reads a biome's picture
	 * @param enabled whether the "Animated backgrounds" setting is on
	 */
	BiomeStills(BiomeTable biomes, Executor executor, Loader loader, BooleanSupplier enabled)
	{
		this.biomes = biomes;
		this.executor = executor;
		this.loader = loader;
		this.enabled = enabled;
	}

	/**
	 * Creates the pictures from the bundled backgrounds.
	 *
	 * @param biomes which biome each species lives in
	 * @param executor where files are read
	 * @param enabled whether the "Animated backgrounds" setting is on
	 * @return the pictures
	 */
	static BiomeStills bundled(BiomeTable biomes, Executor executor, BooleanSupplier enabled)
	{
		return new BiomeStills(biomes, executor, BiomeStills::reference, enabled);
	}

	/**
	 * @param species a species' name or key
	 * @return the picture of its home biome, or null when the setting is off, no biome is known or it is not read yet
	 */
	BufferedImage of(String species)
	{
		String biome = enabled.getAsBoolean() ? biomes.of(species) : null;
		if (biome == null)
			return null;

		if (asked.add(biome))
			executor.execute(() -> read(biome));

		return ready.get(biome);
	}

	/** A biome that cannot be read is not asked for again, and its creatures keep the plain backdrop. */
	private void read(String biome)
	{
		try
		{
			ready.put(biome, square(loader.load(biome)));
		}
		catch (IOException | RuntimeException e)
		{
			log.debug("Gielinor Go: could not read the {} picture", biome, e);
		}
	}

	private static BufferedImage reference(String biome) throws IOException
	{
		try (InputStream in = BiomeStills.class.getResourceAsStream("biomes/" + biome + "/reference.jpg"))
		{
			BufferedImage read = in == null ? null : ImageIO.read(in);
			if (read == null)
				throw new IOException("Unusable reference picture for " + biome);

			return read;
		}
	}

	/**
	 * Cuts the middle square out of a picture, blurs it and darkens it, so that a small creature in front of it is the
	 * only sharp thing in the portrait.
	 */
	private static BufferedImage square(BufferedImage whole)
	{
		BufferedImage blocks = blocks(whole);
		int over = SIDE / BLOCKS / 2;
		BufferedImage out = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			g.drawImage(blocks, -over, -over, SIDE + 2 * over, SIDE + 2 * over, null);
			g.setColor(SHADE);
			g.fillRect(0, 0, SIDE, SIDE);
		}
		finally
		{
			g.dispose();
		}

		return out;
	}

	/** Averages the middle square of a picture into {@value #BLOCKS} by {@value #BLOCKS} pixels. */
	private static BufferedImage blocks(BufferedImage whole)
	{
		int side = Math.min(whole.getWidth(), whole.getHeight());
		int left = (whole.getWidth() - side) / 2;
		int top = (whole.getHeight() - side) / 2;
		BufferedImage out = new BufferedImage(BLOCKS, BLOCKS, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < BLOCKS; y++)
		{
			int fromY = top + y * side / BLOCKS;
			int height = Math.max(1, top + (y + 1) * side / BLOCKS - fromY);
			for (int x = 0; x < BLOCKS; x++)
			{
				int fromX = left + x * side / BLOCKS;
				int width = Math.max(1, left + (x + 1) * side / BLOCKS - fromX);
				out.setRGB(x, y, average(whole.getRGB(fromX, fromY, width, height, null, 0, width)));
			}
		}

		return out;
	}

	private static int average(int[] pixels)
	{
		long red = 0;
		long green = 0;
		long blue = 0;
		for (int pixel : pixels)
		{
			red += pixel >> 16 & 0xFF;
			green += pixel >> 8 & 0xFF;
			blue += pixel & 0xFF;
		}

		int count = pixels.length;
		return (int) (red / count) << 16 | (int) (green / count) << 8 | (int) (blue / count);
	}
}
