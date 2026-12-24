/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Tests that the intro's moving pictures are let go once it has closed (#580). */
public class IntroPictureMemoryTest
{
	private static final int FRAMES = 6;

	/** A cast whose loops are remembered only weakly, apart from the cast's own hold on them. */
	private static final class LoopCast implements IntroPage.Cast
	{
		private final Map<String, IdleStrip> strips = new HashMap<>();
		private final List<WeakReference<BufferedImage>> drawn;

		private LoopCast(List<WeakReference<BufferedImage>> drawn)
		{
			this.drawn = drawn;
		}

		private IdleStrip strip(String key)
		{
			return strips.computeIfAbsent(key, unused ->
			{
				List<BufferedImage> pictures = new ArrayList<>();
				long[] millis = new long[FRAMES];
				for (int i = 0; i < FRAMES; i++)
				{
					BufferedImage image = new BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB);
					for (int y = 10; y < 90; y++)
						image.setRGB(40 + i, y, 0xFF336699);

					pictures.add(image);
					drawn.add(new WeakReference<>(image));
					millis[i] = 120;
				}

				return new IdleStrip(pictures, millis);
			});
		}

		@Override
		public boolean ready()
		{
			return true;
		}

		@Override
		public IntroFlow start(boolean replay, long nowMs)
		{
			return new IntroFlow(IntroScript.load(new Gson()), replay, false, WindowLook.GLASS_SILVER,
				WindowAnimation.SHARD, nowMs);
		}

		@Override
		public IdleStrip speaker(IntroScript.Speaker who, IntroScript.Emote emote)
		{
			return strip(who + " " + emote);
		}

		@Override
		public IdleStrip creature(String species, int npcId)
		{
			return strip(species);
		}

		@Override
		public void finish()
		{
		}

		@Override
		public void writeBattleType(boolean turnBased)
		{
		}

		@Override
		public void writeLook(WindowLook look)
		{
		}

		@Override
		public void pickStarter(int index)
		{
		}

		@Override
		public void writeAnimation(WindowAnimation animation)
		{
			return;
		}
	}

	/** Plays the intro up to the starter pick in a large window, then closes it and forgets the window. */
	private static List<WeakReference<BufferedImage>> play()
	{
		List<WeakReference<BufferedImage>> drawn = new ArrayList<>();
		PartyRig rig = new PartyRig();
		rig.theme = WindowTheme.RUNELITE_GLASS;
		rig.motion = MotionMode.FULL;
		Dimension size = WindowFit.sizeFor(WindowFit.introFraction(1280, 800), 1280, 800);
		rig.width = size.width;
		rig.height = size.height;
		StarterView starter = new StarterView(PartyRig.creature("Imp", 5, 1.0, null), "Grows into Lesser demon (20)");
		rig.pages.intro(new LoopCast(drawn));
		rig.publish(PartyRig.state(Collections.emptyList()).withStarters(Arrays.asList(starter))
			.withIntroOffered(true), false);
		rig.open();
		rig.now += 5_000;
		rig.paint();
		rig.click(WindowPages.ID_INTRO_HEAR);
		for (int lines = 0; lines < 30 && rig.shell.introPage() != null; lines++)
		{
			IntroFlow flow = rig.shell.introPage().flow();
			for (int i = 0; i < 12; i++)
			{
				rig.now += 400;
				rig.paint();
			}

			if (flow.line().kind() == IntroScript.Kind.STARTER)
				break;

			if (flow.line().kind() == IntroScript.Kind.OPEN_JAR)
				flow.openJar(rig.now);
			else if (flow.line().kind() == IntroScript.Kind.TALK)
				flow.advance(rig.now, false);
			else
				flow.confirm(rig.now);
		}

		rig.shell.close(rig.now, ShellMotion.Phase.CLOSE);
		return drawn;
	}

	@Test
	public void noLoopPictureOutlivesTheClosedIntro() throws InterruptedException
	{
		List<WeakReference<BufferedImage>> drawn = play();
		assertFalse("the intro drew no loop", drawn.isEmpty());
		long held = drawn.size();
		for (int attempt = 0; attempt < 50 && held > 0; attempt++)
		{
			System.gc();
			Thread.sleep(20);
			held = drawn.stream()
				.filter(picture -> picture.get() != null)
				.count();
		}

		assertEquals("loop pictures still held, of " + drawn.size(), 0, held);
	}

	@Test
	public void theScaledCopiesStayUnderTheByteLimit()
	{
		CrispImages.clear();
		BufferedImage source = new BufferedImage(SpeakerPortraits.SIZE, SpeakerPortraits.SIZE,
			BufferedImage.TYPE_INT_ARGB);
		for (int side = 700; side < 760; side++)
			CrispImages.fitted(source, side);

		assertTrue("held " + CrispImages.cachedBytes(), CrispImages.cachedBytes() <= CrispImages.MAX_BYTES);
		CrispImages.clear();
		assertEquals(0, CrispImages.cached());
	}
}
