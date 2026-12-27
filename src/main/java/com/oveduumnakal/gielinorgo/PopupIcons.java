/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The painted pictures on the popup bubbles: Info, Switch, Item, Run and Start Combat on the bubbles over a creature,
 * and Bag, Collection, Tasks, Storage and Battle on the quick-nav bubbles round the jar. They are one set, in one
 * style, cut from a single sheet by {@code scripts/cut-popup-icons.py} into transparent 128 pixel squares. A picture
 * that cannot be read gives nothing, and the caller draws its older plain glyph instead. Holds no RuneLite types.
 */
final class PopupIcons
{
	/** The side of a picture on a bubble, as a multiple of the bubble's radius: it fills the inner circle. */
	static final double FACE = 1.75;

	/** The same on a bubble of the Field journal, whose rim is wider. */
	static final double PENCILLED_FACE = 1.32;

	/** The share of its full opacity a greyed picture keeps. */
	private static final float DISABLED = 0.55f;

	private static final Logger log = LoggerFactory.getLogger(PopupIcons.class);
	private static final Map<Icon, BufferedImage> LOADED = new ConcurrentHashMap<>();

	/** The pictures of the set. */
	enum Icon
	{
		/** The abbreviated card. */
		INFO("info"),

		/** Brings another creature out. */
		SWITCH("switch"),

		/** Uses an item. */
		ITEM("item"),

		/** Runs from the battle. */
		RUN("run"),

		/** Starts a battle with a creature. */
		COMBAT("combat"),

		/** The Bag page. */
		BAG("bag"),

		/** The Collection page. */
		COLLECTION("collection"),

		/** The Tasks page. */
		TASKS("tasks"),

		/** The Storage page. */
		STORAGE("storage"),

		/** The Battle page: champions, the Elite challenge and friends. */
		BATTLE("battle");

		private final String file;

		Icon(String file)
		{
			this.file = file;
		}

		/** @return the name of the picture's file, without its ending */
		String file()
		{
			return file;
		}
	}

	private PopupIcons()
	{
	}

	/**
	 * Gives the picture of a window page.
	 *
	 * @param tab the page
	 * @return its picture, or null for Party, which has none: the jar is its picture
	 */
	static Icon of(WindowTab tab)
	{
		switch (tab)
		{
			case BAG: return Icon.BAG;
			case COLLECTION: return Icon.COLLECTION;
			case TASKS: return Icon.TASKS;
			case STORAGE: return Icon.STORAGE;
			case BATTLE: return Icon.BATTLE;
			default: return null;
		}
	}

	/**
	 * Finds a picture, reading it the first time.
	 *
	 * @param icon the picture
	 * @return the transparent square picture, or null when it cannot be read
	 */
	static BufferedImage image(Icon icon)
	{
		BufferedImage found = LOADED.get(icon);
		if (found != null)
			return found;

		try (InputStream in = PopupIcons.class.getResourceAsStream("popup/" + icon.file() + ".png"))
		{
			if (in == null)
				return null;

			BufferedImage read = ImageIO.read(in);
			if (read != null)
				LOADED.put(icon, read);

			return read;
		}
		catch (IOException | RuntimeException e)
		{
			log.debug("Gielinor Go: could not read the {} picture", icon, e);
			return null;
		}
	}

	/**
	 * Draws a picture centred on a bubble, sharply at the size it lands on screen.
	 *
	 * @param g the graphics, whose composite is restored
	 * @param icon the picture
	 * @param cx the bubble's centre across
	 * @param cy the bubble's centre down
	 * @param r the bubble's radius
	 * @param disabled whether the bubble is greyed, which fades the picture
	 * @param pencilled whether it is drawn in pencil, as the Field journal has it
	 * @return whether it was drawn; false when the picture cannot be read
	 */
	static boolean draw(Graphics2D g, Icon icon, double cx, double cy, double r, boolean disabled, boolean pencilled)
	{
		BufferedImage read = image(icon);
		if (read == null)
			return false;

		BufferedImage image = pencilled ? PencilIcons.of(icon, read) : read;

		Composite saved = g.getComposite();
		if (disabled && saved instanceof AlphaComposite)
			g.setComposite(AlphaComposite.SrcOver.derive(((AlphaComposite) saved).getAlpha() * DISABLED));

		double side = r * (pencilled ? PENCILLED_FACE : FACE);
		CrispImages.draw(g, image, cx - side / 2.0, cy - side / 2.0, side);
		g.setComposite(saved);
		return true;
	}
}
