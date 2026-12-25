/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

/**
 * Holds the Field journal theme to recorded pictures, as {@link SolidLookTest} does for the solid look: every
 * primitive, the wild bubbles and the Info card painted with {@link WindowTheme#FIELD_JOURNAL} over a fixed scene, all
 * by the same {@link Hand}.
 * Record with {@code SOLID_LOOK_RECORD=1}; the pictures live in {@code src/test/resources/.../paper-look/}.
 */
public class PaperLookTest
{
	private static final String FOLDER = "paper-look";
	private static final double[] SCALES = {1.0, 1.5};

	/** The grain and the gradients round a few levels apart on another machine. */
	private static final int NOISE = 4;

	/** The most pixels that may differ past the noise: soft corners anti-alias differently under Java 11 and 21. */
	private static final double SHARE = 0.025;

	/**
	 * The most a channel may differ by in a pixel: anything. Java 21 makes the bold handwriting a little wider than
	 * Java 11, so a letter may stand a pixel further. How many pixels may differ is what holds the look.
	 */
	private static final int WORST = 255;

	@Test
	public void everyPrimitiveLooksAsRecorded()
	{
		for (double scale : SCALES)
			SolidLookTest.check(FOLDER, "primitives-" + scale, LookSheet.primitives(WindowTheme.FIELD_JOURNAL, scale),
				NOISE, SHARE, WORST);
	}

	@Test
	public void theWildBubblesLookAsRecorded()
	{
		SolidLookTest.check(FOLDER, "bubbles-1.0", LookSheet.bubbles(WindowTheme.FIELD_JOURNAL, 1.0), NOISE, SHARE,
			WORST);
	}

	@Test
	public void theInfoCardLooksAsRecorded()
	{
		for (double scale : SCALES)
			SolidLookTest.check(FOLDER, "card-" + scale, LookSheet.card(WindowTheme.FIELD_JOURNAL, scale), NOISE, SHARE,
				WORST);
	}
}
