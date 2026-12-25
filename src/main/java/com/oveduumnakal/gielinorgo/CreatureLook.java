/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;

import net.runelite.api.JagexColor;

/**
 * How creatures in the scene come and go: the animation picked for the window, and for Sketch the colours they are
 * drawn with, which follow the theme.
 */
final class CreatureLook
{
	private static final int LIGHT_HALO = 0xFFF4DC;
	private static final int DARK_HALO = 0x14110D;
	private static final int RGB = 0xFFFFFF;

	/** The most saturation the sheet keeps on a model, of 7: shading would turn a stronger one mustard. */
	private static final int PALE = 1;

	private final WindowAnimation animation;
	private final Color ink;
	private final Color halo;
	private final int paper;

	private CreatureLook(WindowAnimation animation, Color ink, Color halo, int paper)
	{
		this.animation = animation;
		this.ink = ink;
		this.halo = halo;
		this.paper = paper;
	}

	/**
	 * @param theme the theme, which gives ink on paper or chalk on a dark sheet
	 * @param animation the animation
	 * @return the look
	 */
	static CreatureLook of(WindowTheme theme, WindowAnimation animation)
	{
		return new CreatureLook(animation, theme.pencil(), new Color(theme.paper() ? LIGHT_HALO : DARK_HALO),
			theme.color(ThemeColor.WINDOW).getRGB() & RGB);
	}

	/** @return the animation */
	WindowAnimation animation()
	{
		return animation;
	}

	/** @return whether creatures build up from their own triangles, as in Tessellation */
	boolean shards()
	{
		return animation == WindowAnimation.SHARD;
	}

	/** @return whether creatures are drawn line by line, as in Sketch */
	boolean drawn()
	{
		return animation == WindowAnimation.SKETCH;
	}

	/** @return the colour of the lines */
	Color ink()
	{
		return ink;
	}

	/** @return the colour round the lines that keeps them readable over the scene */
	Color halo()
	{
		return halo;
	}

	/** @return the colour of the bare sheet, as red, green and blue */
	int paper()
	{
		return paper;
	}

	/** @return the colour of the bare sheet in the game's packed form, pale enough that its shaded side stays paper */
	short packedPaper()
	{
		short packed = JagexColor.rgbToHSL(paper, 1.0);
		return JagexColor.packHSL(JagexColor.unpackHue(packed),
			Math.min(PALE, JagexColor.unpackSaturation(packed)), JagexColor.unpackLuminance(packed));
	}
}
