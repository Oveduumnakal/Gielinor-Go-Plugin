/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Checks that the window's creature pictures build themselves up once, and fall back to fading in. */
public class PortraitBuildUpTest
{
	private static final String RAT = "Giant rat";

	/** A source that answers only when told to. */
	private static final class Holding implements PortraitSource
	{
		private final List<Consumer<BufferedImage>> pictures = new ArrayList<>();
		private final List<Consumer<IdleStrip>> builds = new ArrayList<>();

		@Override
		public void request(String speciesName, Consumer<BufferedImage> onReady)
		{
			pictures.add(onReady);
		}

		@Override
		public void requestBuild(String speciesName, int npcId, Consumer<IdleStrip> onReady)
		{
			builds.add(onReady);
		}
	}

	private final long[] clock = {1000};
	private final Holding source = new Holding();
	private final PortraitCache cache = new PortraitCache(source, () -> clock[0]);
	private final BufferedImage still = picture();
	private final BufferedImage first = picture();
	private final BufferedImage last = picture();
	private final IdleStrip strip = new IdleStrip(Arrays.asList(first, last), new long[] {500, 500});

	@Test
	public void aLatePictureWaitsHiddenThenBuildsUpOnce()
	{
		cache.buildUp(() -> true);
		cache.image(RAT, 0);
		source.pictures.get(0).accept(still);

		assertEquals("a build-up is asked for", 1, source.builds.size());
		assertEquals("the still picture waits, hidden", 0.0, alpha(), 0.0);
		assertNull(cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL));

		clock[0] += 300;
		source.builds.get(0).accept(strip);
		assertSame(first, cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL));
		assertEquals(0.0, alpha(), 0.0);

		clock[0] += 700;
		assertSame(last, cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL));

		clock[0] += 400;
		assertNull("it plays once", cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL));
		assertEquals("the still picture is there at once after it", 1.0, alpha(), 0.0);
	}

	@Test
	public void withTheEffectOffALatePictureFadesIn()
	{
		cache.image(RAT, 0);
		source.pictures.get(0).accept(still);

		assertTrue(source.builds.isEmpty());
		assertNull(cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL));
		assertEquals(0.0, alpha(), 0.0);
		clock[0] += WindowTimes.PORTRAIT_FADE;
		assertEquals(1.0, alpha(), 0.0);
	}

	@Test
	public void aBuildUpThatNeverComesFadesInAfterTheWait()
	{
		cache.buildUp(() -> true);
		cache.image(RAT, 0);
		source.pictures.get(0).accept(still);

		clock[0] += PortraitCache.BUILD_WAIT;
		assertEquals(0.0, alpha(), 0.0);
		clock[0] += WindowTimes.PORTRAIT_FADE;
		assertEquals(1.0, alpha(), 0.0);
		source.builds.get(0).accept(strip);
		assertNull("a build-up too late is not played", cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL));
	}

	@Test
	public void aReaderWithoutMotionLeavesTheBuildUpForTheOthers()
	{
		cache.buildUp(() -> true);
		cache.image(RAT, 0);
		source.pictures.get(0).accept(still);
		source.builds.get(0).accept(strip);

		assertNull(cache.buildFrame(RAT, 0, clock[0], MotionMode.OFF));
		assertEquals(1.0, cache.alpha(RAT, 0, clock[0], MotionMode.OFF), 0.0);

		assertSame(first, cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL));
	}

	@Test
	public void aNewCreatureBuildsUpAgain()
	{
		cache.buildUp(() -> true);
		cache.image(RAT, 0);
		source.pictures.get(0).accept(still);
		source.builds.get(0).accept(strip);
		cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL);
		clock[0] += 2000;
		assertNull(cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL));

		cache.replay(RAT, 0);
		assertEquals(2, source.builds.size());
		source.builds.get(1).accept(strip);
		assertSame(first, cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL));
	}

	@Test
	public void withoutWindowAnimationsThereIsNoBuildUp()
	{
		cache.buildUp(() -> true);
		cache.image(RAT, 0);
		source.pictures.get(0).accept(still);
		source.builds.get(0).accept(strip);

		assertNull(cache.buildFrame(RAT, 0, clock[0], MotionMode.OFF));
		assertEquals(1.0, cache.alpha(RAT, 0, clock[0], MotionMode.OFF), 0.0);
	}

	@Test
	public void aBuildUpCutShortIsLetGoOnceItsLengthHasPassed()
	{
		cache.buildUp(() -> true);
		cache.image(RAT, 0);
		source.pictures.get(0).accept(still);
		source.builds.get(0).accept(strip);
		cache.buildFrame(RAT, 0, clock[0], MotionMode.FULL);

		clock[0] += 999;
		cache.sweep();
		assertEquals("still playing", 1, cache.buildsHeld());

		clock[0] += 1;
		cache.sweep();
		assertEquals(0, cache.buildsHeld());
		assertEquals("the still picture is shown at once", 1.0, alpha(), 0.0);
	}

	private double alpha()
	{
		return cache.alpha(RAT, 0, clock[0], MotionMode.FULL);
	}

	private static BufferedImage picture()
	{
		BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(1, 1, 0xFFFF0000);
		return image;
	}
}
