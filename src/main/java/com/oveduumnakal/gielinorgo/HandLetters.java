/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The handwritten lettering of the Field journal theme: Excalifont (SIL Open Font License 1.1, beside the font), each
 * letter nudged and tilted a little by the {@link Hand}. Its lines are as high, and about as long, as those of the
 * game's font each face stands in for, so nothing on a page moves. A letter it does not have is written in the game's
 * font. Holds no RuneLite types besides {@link WindowFonts}.
 */
final class HandLetters
{
	private static final Logger log = LoggerFactory.getLogger(HandLetters.class);
	private static final String FILE = "fonts/Excalifont-Regular.ttf";

	/** How far one letter tilts and moves at most, the way a line of writing waves, and how much it climbs. */
	private static final double TILT = 0.035;
	private static final double NUDGE = 0.225;
	private static final double WAVE = 0.32;
	private static final double WAVE_STEP = 0.8;
	private static final double CLIMB = 0.006;

	/** How far the letters stand above the game font's baseline, as a share of their size: their tails hang lower. */
	private static final double RISE = 0.13;

	/** Where in a letter it turns, above the baseline. */
	private static final double MIDDLE = 4;

	/** Where the heights of a line are in a font file's "hhea" table and again in its "OS/2" table. */
	private static final int ASCENT_AT = 4;
	private static final int LINE_AT = 68;

	/** Where that table says how many letters have a width of their own, counted from there. */
	private static final int WIDTHS_FROM_ASCENT = 30;

	/** How close letters stand beside how the font has them, so a text is about as long as in the game's font. */
	private static final double CLOSE = 0.93;

	/** Gives letters their true shape, not one fitted to whole pixels. */
	private static final FontRenderContext EXACT = new FontRenderContext(null, true, true);

	/** How much smaller letters get at each try to fit a text, and how often. */
	private static final float SMALLER = 0.05f;
	private static final int SMALLER_STEPS = 4;

	private static final Map<WindowFonts.Face, Font> FACES = new EnumMap<>(WindowFonts.Face.class);
	private static final Map<WindowFonts.Face, Map<Integer, Font>> SIZES = new EnumMap<>(WindowFonts.Face.class);
	private static final Map<Font, Map<Character, Shape>> OUTLINES = new HashMap<>();
	private static boolean loaded;

	private HandLetters()
	{
	}

	/** Reads the font, which takes longer than a frame has. Whoever needs it before that waits for it. */
	static synchronized void load()
	{
		if (loaded)
			return;

		loaded = true;
		try (InputStream in = HandLetters.class.getResourceAsStream(FILE))
		{
			if (in == null)
				throw new IOException("no " + FILE);

			byte[] file = in.readAllBytes();
			FACES.put(WindowFonts.Face.SMALL, face(file, 11, 1, 0.69));
			FACES.put(WindowFonts.Face.REGULAR, face(file, 14, 2, 0.7896));
			FACES.put(WindowFonts.Face.BOLD, face(file, 14, 2, 0.8232).deriveFont(Font.BOLD, 0.8232f));
		}
		catch (IOException | FontFormatException e)
		{
			log.warn("Gielinor Go: could not read the Field journal's lettering", e);
			FACES.clear();
		}
	}

	/**
	 * Makes a face whose lines are as high as those of the game's font.
	 *
	 * @param file the font file
	 * @param above how far a line of the game's font goes above the baseline at its native size, in pixels
	 * @param below how far it goes below
	 * @param size how large the letters are beside the game's font
	 * @return the face, at a size of 1 for each pixel of the game's font
	 */
	private static Font face(byte[] file, int above, int below, double size) throws IOException, FontFormatException
	{
		byte[] own = file.clone();
		ByteBuffer data = ByteBuffer.wrap(own);
		int unitsPerEm = data.getShort(table(own, "head") + 18);
		double unit = unitsPerEm / (size * WindowFonts.NATIVE_PX);
		int heights = table(own, "hhea") + ASCENT_AT;
		for (int at : new int[] {heights, table(own, "OS/2") + LINE_AT})
		{
			data.putShort(at, (short) Math.floor((above - 0.02) * unit));
			data.putShort(at + 2, (short) -Math.floor((below - 0.02) * unit));
			data.putShort(at + 4, (short) 0);
		}

		int widths = table(own, "hmtx");
		for (int i = 0; i < data.getShort(heights + WIDTHS_FROM_ASCENT); i++)
			data.putShort(widths + 4 * i, (short) Math.round(data.getShort(widths + 4 * i) * CLOSE));

		return Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(own))
			.deriveFont((float) size);
	}

	private static int table(byte[] file, String name) throws IOException
	{
		ByteBuffer data = ByteBuffer.wrap(file);
		for (int i = 0; i < data.getShort(4); i++)
		{
			int at = 12 + 16 * i;
			if (name.equals(new String(file, at, 4, StandardCharsets.US_ASCII)))
				return data.getInt(at + 8);
		}

		throw new IOException("no " + name + " in " + FILE);
	}

	/**
	 * Gives a font at a whole multiple of the game font's native size. Fonts are cached.
	 *
	 * @param face which of the game's fonts it stands in for
	 * @param step the multiple
	 * @return the font, or the game's own when the lettering cannot be read
	 */
	static synchronized Font ofStep(WindowFonts.Face face, int step)
	{
		load();
		Font own = FACES.get(face);
		if (own == null)
			return WindowFonts.ofStep(face, step);

		int times = Math.max(1, Math.min(WindowFonts.MAX_STEP, step));
		float px = times * WindowFonts.NATIVE_PX * own.getSize2D();
		Map<Integer, Font> sizes = SIZES.computeIfAbsent(face, f -> new HashMap<>());
		return sizes.computeIfAbsent(times, s -> own.deriveFont(px));
	}

	/**
	 * Writes a text a little smaller when it is longer than its room, which the game's own letters may just fit.
	 *
	 * @param g the graphics, for the font's measures
	 * @param font the font
	 * @param text the text
	 * @param width the room in pixels
	 * @return the largest font the text fits in, or the smallest that still reads
	 */
	static Font fitted(Graphics2D g, Font font, String text, int width)
	{
		Font fits = font;
		for (int i = 1; i <= SMALLER_STEPS && g.getFontMetrics(fits).stringWidth(text) > width; i++)
			fits = font.deriveFont(font.getSize2D() * (1 - i * SMALLER));

		return fits;
	}

	/**
	 * Writes a text that takes several lines a little smaller when it has more of them than its box has room for.
	 *
	 * @param g the graphics, for the font's measures
	 * @param font the font
	 * @param text the text
	 * @param box the room
	 * @return the largest font all lines fit in, or the smallest that still reads
	 */
	static Font fitted(Graphics2D g, Font font, String text, Rectangle box)
	{
		Font fits = font;
		for (int i = 1; i <= SMALLER_STEPS && tooLong(g.getFontMetrics(fits), text, box); i++)
			fits = font.deriveFont(font.getSize2D() * (1 - i * SMALLER));

		return fits;
	}

	private static boolean tooLong(FontMetrics metrics, String text, Rectangle box)
	{
		int lines = box.height / Math.max(1, metrics.getHeight());
		return lines > 0 && box.width > 0 && TextLayout.plain(text, metrics, box.width, lines + 1).lineCount() > lines;
	}

	/**
	 * Writes a text.
	 *
	 * @param g the graphics, whose colour it is written in
	 * @param text the text
	 * @param x the left edge
	 * @param y the baseline
	 * @param font the font, from {@link #ofStep}
	 * @param drawer whose writing it is
	 */
	static void draw(Graphics2D g, String text, int x, int y, Font font, Hand drawer)
	{
		Hand hand = drawer.whole();
		FontMetrics metrics = g.getFontMetrics(font);
		int room = metrics.getHeight() / 2;
		Color color = g.getColor();
		Rectangle2D bounds = new Rectangle2D.Double(x - room, y - metrics.getAscent() - room,
			metrics.stringWidth(text) + 2 * room, metrics.getHeight() + 2 * room);
		PaperPrints.draw(g, bounds, hand, Arrays.asList(text, font, color), own ->
		{
			own.setColor(color);
			write(own, metrics, text, x, y, font, hand);
		}, own ->
		{
			own.setColor(color);
			own.setFont(font);
			own.drawString(text, x, y - (float) (RISE * font.getSize2D()));
		});
	}

	private static void write(Graphics2D g, FontMetrics metrics, String text, int x, int y, Font font, Hand hand)
	{
		int width = metrics.stringWidth(text);
		Random chance = hand.chance(new Rectangle2D.Double(x, y, 1, 1), 90);
		double loose = hand.loose;
		double size = font.getSize2D() / WindowFonts.NATIVE_PX;
		double climb = Hand.off(chance, CLIMB) * loose;
		double wave = chance.nextDouble() * 2 * Math.PI;
		int at = 0;
		Path2D line = new Path2D.Double();
		for (int i = 0; i < text.length(); i++)
		{
			char letter = text.charAt(i);
			int next = metrics.stringWidth(text.substring(0, i + 1));
			double turn = Hand.off(chance, TILT) * loose;
			double up = (Math.sin(wave + i * WAVE_STEP) * WAVE + Hand.off(chance, NUDGE)) * loose * size
				+ climb * (at - width / 2.0);
			AffineTransform place = AffineTransform.getTranslateInstance(x + at, y + up - RISE * font.getSize2D());
			place.rotate(turn, (next - at) / 2.0, -MIDDLE * size);
			line.append(outline(letter, font).getPathIterator(place), false);
			at = next;
		}

		g.fill(line);
	}

	private static synchronized Shape outline(char letter, Font font)
	{
		return OUTLINES.computeIfAbsent(font, f -> new HashMap<>())
			.computeIfAbsent(letter, c -> outlineOf(c, font));
	}

	private static Shape outlineOf(char letter, Font font)
	{
		Font game = WindowFonts.ofStep(WindowFonts.Face.REGULAR, 1)
			.deriveFont(font.getSize2D() / 0.79f);
		Font has = font.canDisplay(letter) || !game.canDisplay(letter) ? font : game;
		return has.createGlyphVector(EXACT, new char[] {letter})
			.getOutline();
	}
}
