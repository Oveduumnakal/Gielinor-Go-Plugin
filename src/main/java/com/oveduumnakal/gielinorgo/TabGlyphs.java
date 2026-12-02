/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;

/**
 * The pictures that stand for the pages of the painted window on the quick-nav bubbles, drawn the way the Info and
 * Battle bubbles over a wild creature are: blocks on a sixteen by sixteen grid, scaled by whole pixels, light on the
 * bubble with a dark outline all round. A backpack for Bag, a scroll for Collection, a checklist for Tasks and a chest
 * for Storage; Battle uses the wild creature's Battle picture instead. Holds no RuneLite types.
 */
final class TabGlyphs
{
	/** A block of a picture: where it is on the grid, how big, and whether it is a dark detail on the light shape. */
	private static final class Block
	{
		private final int x;
		private final int y;
		private final int width;
		private final int height;
		private final boolean detail;

		private Block(int x, int y, int width, int height, boolean detail)
		{
			this.x = x;
			this.y = y;
			this.width = width;
			this.height = height;
			this.detail = detail;
		}
	}

	private static final Block[] BAG = {
		light(6, 1, 4, 2), light(3, 3, 10, 12), light(1, 8, 2, 5), light(13, 8, 2, 5),
		dark(3, 7, 10, 1), dark(7, 5, 2, 2), dark(5, 10, 6, 1), dark(5, 13, 6, 1), dark(5, 10, 1, 4),
		dark(10, 10, 1, 4)};

	private static final Block[] COLLECTION = {
		light(2, 1, 12, 3), light(4, 4, 8, 8), light(2, 12, 12, 3),
		dark(6, 5, 4, 1), dark(6, 7, 4, 1), dark(6, 9, 4, 1)};

	private static final Block[] TASKS = {
		light(1, 1, 5, 4), light(1, 6, 5, 4), light(1, 11, 5, 4),
		light(8, 2, 7, 2), light(8, 7, 7, 2), light(8, 12, 7, 2),
		dark(2, 3, 1, 1), dark(3, 4, 1, 1), dark(4, 3, 1, 1), dark(5, 2, 1, 1),
		dark(2, 8, 1, 1), dark(3, 9, 1, 1), dark(4, 8, 1, 1), dark(5, 7, 1, 1),
		dark(2, 12, 3, 2)};

	private static final Block[] STORAGE = {
		light(3, 2, 10, 1), light(2, 3, 12, 4), light(2, 7, 12, 7),
		dark(2, 7, 12, 1), dark(7, 6, 2, 4), dark(2, 13, 12, 1)};

	private static final Block[] BATTLE = {
		light(3, 1, 10, 3), light(3, 4, 10, 6), light(4, 10, 8, 2), light(5, 12, 6, 2), light(6, 14, 4, 1),
		dark(7, 5, 2, 2), dark(5, 6, 6, 2), dark(7, 8, 2, 2)};

	private TabGlyphs()
	{
	}

	private static Block light(int x, int y, int width, int height)
	{
		return new Block(x, y, width, height, false);
	}

	private static Block dark(int x, int y, int width, int height)
	{
		return new Block(x, y, width, height, true);
	}

	/**
	 * Gives the colour of a page's bubble.
	 *
	 * @param tab the page
	 * @return the colour of the glass or band
	 */
	static Color base(WindowTab tab)
	{
		switch (tab)
		{
			case BAG: return new Color(0x4C9A3F);
			case COLLECTION: return new Color(0x7A5CB8);
			case TASKS: return new Color(0xE0A030);
			case STORAGE: return new Color(0x3F7FA8);
			case BATTLE: return new Color(0xC0483C);
			default: return new Color(0x6C7A89);
		}
	}

	/**
	 * Draws the plain block picture of a page, for when its painted picture ({@link PopupIcons}) cannot be read. Party
	 * has none, and nothing is drawn for it.
	 *
	 * @param g the graphics; its colour and transform are changed and the caller restores them
	 * @param tab the page
	 * @param cx the centre across
	 * @param cy the centre down
	 * @param unit the side of one grid block in pixels; see {@link BubblePainter#glyphUnit(double)}
	 * @param disabled whether the bubble is greyed
	 */
	static void draw(Graphics2D g, WindowTab tab, double cx, double cy, double unit, boolean disabled)
	{
		Block[] blocks = blocks(tab);
		if (blocks.length == 0)
			return;

		AffineTransform saved = g.getTransform();
		g.translate(Math.round(cx - BubblePainter.GRID * unit / 2.0), Math.round(cy - BubblePainter.GRID * unit / 2.0));
		g.scale(unit, unit);
		g.setColor(new Color(BubblePainter.OUTLINE.getRed(), BubblePainter.OUTLINE.getGreen(),
			BubblePainter.OUTLINE.getBlue(), 217));
		for (Block block : blocks)
		{
			if (!block.detail)
				g.fillRect(block.x - 1, block.y - 1, block.width + 2, block.height + 2);
		}

		g.setColor(disabled ? BubblePainter.DISABLED_GLYPH : BubblePainter.INNER);
		for (Block block : blocks)
		{
			if (!block.detail)
				g.fillRect(block.x, block.y, block.width, block.height);
		}

		g.setColor(BubblePainter.OUTLINE);
		for (Block block : blocks)
		{
			if (block.detail)
				g.fillRect(block.x, block.y, block.width, block.height);
		}

		g.setTransform(saved);
	}

	private static Block[] blocks(WindowTab tab)
	{
		switch (tab)
		{
			case BAG: return BAG;
			case COLLECTION: return COLLECTION;
			case TASKS: return TASKS;
			case STORAGE: return STORAGE;
			case BATTLE: return BATTLE;
			default: return new Block[0];
		}
	}
}
