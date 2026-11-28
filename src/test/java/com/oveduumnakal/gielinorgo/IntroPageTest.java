/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Plays the intro in the painted window, from the invitation card to leaving, skipping and finishing. */
public class IntroPageTest
{
	private static final int[][] CANVASES = {{765, 503}, {1024, 768}, {1920, 1080}, {800, 520}, {640, 700}};

	private final IntroScript script = IntroScript.load(new Gson());
	private final PartyRig rig = new PartyRig();
	private int finished;
	private int started;

	private final IntroPage.Cast cast = new IntroPage.Cast()
	{
		@Override
		public boolean ready()
		{
			return true;
		}

		@Override
		public IntroFlow start(boolean replay, long nowMs)
		{
			started++;
			return new IntroFlow(script, replay, false, WindowTheme.RUNELITE_DARK, nowMs);
		}

		@Override
		public IdleStrip speaker(IntroScript.Speaker who, IntroScript.Emote emote)
		{
			BufferedImage picture = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
			return new IdleStrip(Collections.singletonList(picture), new long[] {600});
		}

		@Override
		public void finish()
		{
			finished++;
		}
	};

	private void invite()
	{
		List<StarterView> offer = Arrays.asList(
			new StarterView(PartyRig.creature("Imp", 5, 1.0, null), "Grows into Lesser demon (20)"),
			new StarterView(PartyRig.creature("Bat", 5, 1.0, null), "Does not evolve"));
		rig.pages.intro(cast);
		rig.publish(PartyRig.state(Collections.emptyList()).withStarters(offer)
			.withIntroOffered(true), false);
		rig.open();
	}

	private void key(int code)
	{
		rig.shell.onKey(code, 0, rig.now);
		rig.paint();
	}

	private int section()
	{
		return rig.shell.introPage()
			.flow()
			.line()
			.section();
	}

	private String words()
	{
		return rig.shell.introPage()
			.flow()
			.line()
			.text();
	}

	@Test
	public void theInvitationStandsWhereTheStarterCardsWouldAndNothingOpensByItself()
	{
		invite();

		assertTrue(rig.ids().containsAll(Arrays.asList(WindowPages.ID_INTRO_HEAR, WindowPages.ID_INTRO_SKIP)));
		assertFalse(rig.ids().contains("starter:0"));
		assertNull(rig.shell.introPage());
	}

	@Test
	public void skipAndJustPickRecordsTheIntroAsSeen()
	{
		invite();

		rig.click(WindowPages.ID_INTRO_SKIP);

		assertEquals(1, finished);
		assertEquals(0, started);
	}

	@Test
	public void aClickAnywhereOnThePageMovesOnAndBackspaceGoesBack()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		String first = words();

		rig.click(IntroPage.ID_NEXT);
		String second = words();
		key(KeyEvent.VK_SPACE);
		String third = words();
		key(KeyEvent.VK_BACK_SPACE);

		assertFalse(first.equals(second));
		assertFalse(second.equals(third));
		assertEquals(second, words());
		assertEquals(0, finished);
	}

	@Test
	public void enterPressesSkipOnlyOnceTheKeysAreOnIt()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		key(KeyEvent.VK_ENTER);
		assertEquals(0, finished);

		key(KeyEvent.VK_UP);
		key(KeyEvent.VK_ENTER);

		assertEquals(1, finished);
	}

	@Test
	public void leavingKeepsThePlaceAndTheInvitation()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		rig.click(IntroPage.ID_NEXT);
		String left = words();

		key(KeyEvent.VK_ESCAPE);
		assertNull(rig.shell.introPage());
		assertTrue(rig.shell.isOpen());
		rig.click(WindowPages.ID_INTRO_HEAR);
		assertEquals(left, words());

		rig.shell.close(rig.now, ShellMotion.Phase.COMBAT_CLOSE);
		rig.open();
		rig.click(WindowPages.ID_INTRO_HEAR);
		assertEquals(left, words());
		assertEquals(1, started);

		rig.click(WindowTab.TASKS.hitId());
		assertNull(rig.shell.introPage());
		assertEquals(0, finished);
	}

	@Test
	public void aForgottenIntroStartsOver()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		String first = words();
		rig.click(IntroPage.ID_NEXT);

		rig.shell.forgetIntro();
		rig.paint();
		rig.click(WindowPages.ID_INTRO_HEAR);

		assertEquals(first, words());
		assertEquals(2, started);
	}

	@Test
	public void theXLeavesAndSkipGoesToTheStarterAndCountsAsSeen()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		rig.click(IntroPage.ID_LEAVE);
		assertNull(rig.shell.introPage());

		rig.click(WindowPages.ID_INTRO_HEAR);
		rig.click(IntroPage.ID_SKIP);

		assertNotNull(rig.shell.introPage());
		assertEquals(IntroScript.Kind.STARTER, rig.shell.introPage()
			.flow()
			.line()
			.kind());
		assertEquals(6, section());
		assertEquals(1, finished);
		assertFalse(rig.ids().contains(IntroPage.ID_SKIP));
	}

	@Test
	public void everyLineFitsItsTwoRowsAtTheSmallestScale()
	{
		int width = (int) Math.ceil(WindowFit.DESIGN_W * WindowFit.MIN_SCALE);
		int height = (int) Math.ceil(WindowFit.DESIGN_H * WindowFit.MIN_SCALE);
		WindowLayout layout = WindowLayout.of(width, height);
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		List<IntroScript.Line> lines = new ArrayList<>(script.lines(false));
		lines.addAll(script.lines(true));
		for (WindowTheme theme : WindowTheme.values())
		{
			WindowStyle style = WindowStyle.of(theme, layout.scale);
			IntroPage.Parts parts = IntroPage.parts(style, layout.body);
			Font font = style.font(WindowFonts.Face.REGULAR, WindowFonts.BODY_UNITS);
			for (IntroScript.Line line : lines)
			{
				List<String> rows = IntroPage.wrap(line.text(), g.getFontMetrics(font), IntroPage.textWidth(style,
					parts));
				assertTrue(line.text(), rows.size() <= IntroPage.TEXT_ROWS);
				assertEquals(line.text(), String.join("", rows));
			}
		}

		g.dispose();
	}

	@Test
	public void everyLinePaintsInsideThePageAtEverySizeAndLook()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		StringBuilder problems = new StringBuilder();
		IntroFlow flow = rig.shell.introPage()
			.flow();
		for (int i = 0; i < script.lines(false).size(); i++)
		{
			for (WindowTheme theme : WindowTheme.values())
			{
				for (int[] canvas : CANVASES)
					problems.append(paintAt(theme, canvas));
			}

			flow.advance(rig.now, false);
			if (flow.line().kind() != IntroScript.Kind.TALK)
				flow.skip(rig.now);
		}

		assertEquals("", problems.toString());
	}

	private String paintAt(WindowTheme theme, int[] canvas)
	{
		Dimension size = WindowFit.sizeFor(WindowFit.DEFAULT_FRACTION, canvas[0], canvas[1]);
		rig.theme = theme;
		rig.width = size.width;
		rig.height = size.height;
		rig.drawn.clear();
		rig.paint();
		Rectangle body = WindowLayout.of(size.width, size.height).body;
		StringBuilder problems = new StringBuilder();
		for (PartyRig.Drawn d : rig.drawn)
		{
			if (d.width > d.box.width || !body.contains(d.box) || d.text.endsWith("..."))
				problems.append(theme).append(' ')
					.append(size.width).append(' ')
					.append(d).append('\n');
		}

		return problems.toString();
	}

	@Test
	public void finishingTheLastLineRecordsItAndClosesTheWindow()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		IntroFlow flow = rig.shell.introPage()
			.flow();
		flow.skip(rig.now);
		flow.starterPicked(rig.now);
		rig.paint();

		rig.click(IntroPage.ID_NEXT);
		rig.click(IntroPage.ID_NEXT);

		assertEquals(1, finished);
		assertFalse(rig.shell.isOpen());
		assertFalse(rig.shell.holdsIntro());
	}
}
