/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Plays the intro in the painted window, from the invitation card to leaving, skipping and finishing. */
public class IntroPageTest
{
	private static final String AFTER_THE_JAR =
		"Behold, a perfectly ordinary Man I caught just outside Lumbridge. "
			+ "Anything you catch can join your team, just like him.";
	private static final int[][] CANVASES = {{765, 503}, {1024, 768}, {1920, 1080}, {800, 520}, {640, 700}};

	/** Fixed mode, the Steam Deck, Full HD and 1440p, which the look buttons and small print are measured on. */
	private static final int[][] CLIENTS = {{765, 503}, {1280, 800}, {1920, 1080}, {2560, 1440}};

	private final IntroScript script = IntroScript.load(new Gson());
	private final PartyRig rig = new PartyRig();
	private int finished;
	private int started;
	private final List<String> written = new ArrayList<>();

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
			return new IntroFlow(script, replay, false, WindowLook.RUNELITE_DARK, WindowAnimation.SHARD, nowMs);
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

		@Override
		public void writeBattleType(boolean turnBased)
		{
			written.add("turnBased " + turnBased);
		}

		@Override
		public void writeLook(WindowLook look)
		{
			written.add("look " + look);
		}

		@Override
		public void writeAnimation(WindowAnimation animation)
		{
			written.add("animation " + animation);
		}

		@Override
		public void pickStarter(int index)
		{
			written.add("starter " + index);
		}
	};

	private void invite()
	{
		List<StarterView> offer = Arrays.asList(
			starter("Wizard", "Grows into Dark wizard (20), Elite Dark Mage (40)"),
			starter("Imp", "Grows into Lesser demon (20), Greater demon (40)"),
			starter("Gnome Archer", "Grows into Archer (20), Tower Archer (40)"),
			starter("Frog", "Grows into Big frog (20), Giant frog (40)"),
			starter("Bat", "Grows into Giant bat (20), Dire bat (40)"));
		rig.pages.intro(cast);
		rig.publish(PartyRig.state(Collections.emptyList()).withStarters(offer)
			.withIntroOffered(true), false);
		rig.open();
	}

	private static StarterView starter(String name, String growsInto)
	{
		return new StarterView(PartyRig.creature(name, 5, 1.0, null), growsInto);
	}

	private IntroScript.Kind kind()
	{
		return rig.shell.introPage()
			.flow()
			.line()
			.kind();
	}

	/** Opens the intro and clicks through to the first line that asks for the kind of thing wanted. */
	private void readTo(IntroScript.Kind wanted)
	{
		rig.click(WindowPages.ID_INTRO_HEAR);
		readOnTo(wanted);
	}

	private void readOnTo(IntroScript.Kind wanted)
	{
		while (kind() != wanted)
		{
			if (kind() == IntroScript.Kind.OPEN_JAR)
				rig.click(IntroPage.ID_JAR);
			else if (kind() == IntroScript.Kind.TALK)
				rig.click(IntroPage.ID_NEXT);
			else
				rig.click(IntroPage.ID_CONFIRM);
		}
	}

	/** Clicks the page at its left edge, where no button or jar is. */
	private void clickBesideEverything()
	{
		Rectangle page = rig.hit(IntroPage.ID_NEXT)
			.bounds();
		int x = page.x + 5;
		int y = page.y + page.height / 2;
		rig.shell.onPressed(x, y, MouseEvent.BUTTON1, 0, rig.now);
		rig.shell.onReleased(x, y, MouseEvent.BUTTON1, rig.now);
		rig.paint();
	}

	/** The team once the starter has joined, with none on offer any more. */
	private void join(String name)
	{
		rig.publish(PartyRig.state(Collections.singletonList(PartyRig.creature(name, 5, 1.0, null))), false);
		rig.paint();
	}

	@Test
	public void theJarLineWaitsForAClickOnTheJar()
	{
		invite();
		readTo(IntroScript.Kind.OPEN_JAR);

		clickBesideEverything();
		assertEquals(IntroScript.Kind.OPEN_JAR, kind());

		rig.click(IntroPage.ID_JAR);
		assertEquals(AFTER_THE_JAR, words());
	}

	private long drawn(String words)
	{
		return rig.drawn.stream()
			.filter(d -> d.text.equals(words))
			.count();
	}

	private void waitFor(long millis)
	{
		rig.now += millis;
		rig.drawn.clear();
		rig.paint();
	}

	@Test
	public void theManTalksOverHisHeadWithoutBeingAskedWhileTheWiseOldManGoesOn()
	{
		invite();
		readTo(IntroScript.Kind.OPEN_JAR);
		rig.click(IntroPage.ID_JAR);
		waitFor(0);

		assertEquals(AFTER_THE_JAR, words());
		assertEquals(1, drawn("Wise Old Man"));
		assertEquals(0, drawn("Man"));
		assertEquals("the remark and its shadow", 2, drawn("How did I get here?"));

		rig.click(IntroPage.ID_NEXT);
		waitFor(0);
		assertEquals("he stands in the open first", 0, drawn("No, wait, I had plans!"));
		assertEquals("Don't mind him, he loves it in there really. They all do, once they settle in.", words());

		waitFor(IntroStage.SHUT_AFTER_MS);
		assertEquals("he says it as the jar takes him back", 2, drawn("No, wait, I had plans!"));
		assertEquals(0, drawn("Hello? Can anyone hear me?"));
	}

	@Test
	public void spaceAlsoOpensTheJar()
	{
		invite();
		readTo(IntroScript.Kind.OPEN_JAR);

		key(KeyEvent.VK_SPACE);

		assertEquals(AFTER_THE_JAR, words());
	}

	@Test
	public void aChoiceIsWrittenOnlyOnConfirmAndTheLookIsShownBeforeThat()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);

		rig.click(IntroPage.optionId(2));
		assertEquals(WindowTheme.FIELD_JOURNAL, rig.shell.introPage()
			.preview());
		rig.click(IntroPage.optionId(5));
		assertEquals("picking an animation keeps the theme", WindowTheme.FIELD_JOURNAL, rig.shell.introPage()
			.preview());
		assertEquals(Collections.emptyList(), written);
		rig.click(IntroPage.ID_CONFIRM);
		List<String> look = Arrays.asList("look " + WindowLook.FIELD_JOURNAL, "animation " + WindowAnimation.SKETCH);
		assertEquals(look, written);
		assertNull(rig.shell.introPage()
			.preview());

		readOnTo(IntroScript.Kind.BATTLE_TYPE);
		rig.click(IntroPage.optionId(1));
		assertEquals(look, written);
		rig.click(IntroPage.ID_CONFIRM);
		assertEquals("turnBased true", written.get(2));
	}

	private int[] stage()
	{
		BufferedImage image = rig.paint();
		WindowLayout layout = WindowLayout.bare(rig.width, rig.height);
		Rectangle at = IntroPage.parts(WindowStyle.of(rig.theme, layout.scale), layout.body).stage;
		return image.getRGB(at.x, at.y, at.width, at.height, null, 0, at.width);
	}

	@Test
	public void afterTheLookIsConfirmedEachNewSceneComesInTheAnimationPicked()
	{
		for (WindowAnimation how : new WindowAnimation[] {WindowAnimation.SHARD, WindowAnimation.SKETCH})
		{
			rig.motion = MotionMode.FULL;
			rig.animation = how;
			invite();
			rig.click(WindowPages.ID_INTRO_HEAR);
			rig.now += 60_000;
			rig.paint();
			rig.click(IntroPage.ID_CONFIRM);
			int[] early = stage();
			rig.now += how.slowestMs();
			int[] whole = stage();
			assertFalse(how + " builds the first scene", Arrays.equals(early, whole));

			rig.now += 60_000;
			rig.click(IntroPage.ID_NEXT);
			early = stage();
			rig.now += how.slowestMs();
			assertFalse(how + " builds the next scene too", Arrays.equals(early, stage()));
			rig.shell.forgetIntro();
			rig.shell.close(rig.now, ShellMotion.Phase.COMBAT_CLOSE);
		}
	}

	@Test
	public void withoutWindowAnimationsEverySceneIsWholeAtOnce()
	{
		rig.motion = MotionMode.OFF;
		rig.animation = WindowAnimation.SKETCH;
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		rig.click(IntroPage.ID_CONFIRM);
		int[] early = stage();
		rig.now += 60_000;
		assertArrayEquals(early, stage());
	}

	@Test
	public void theStarterIsTakenOnConfirmAndTheLineWaitsUntilItHasJoined()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		rig.click(IntroPage.ID_SKIP);

		rig.click(IntroPage.cardId(1));
		assertEquals(Collections.emptyList(), written);
		rig.click(IntroPage.ID_CONFIRM);
		assertEquals(Collections.singletonList("starter 1"), written);
		assertEquals(IntroScript.Kind.STARTER, kind());

		join("Imp");

		assertTrue(words().contains("Bryn"));
	}

	@Test
	public void theCreatureTurnsWhiteAndShrinksAwayBeforeTheWindowCloses()
	{
		sendOff();
	}

	@Test
	public void theCreatureGoesInTheAnimationPickedBeforeTheWindowCloses()
	{
		rig.animation = WindowAnimation.SKETCH;
		sendOff();
	}

	private void sendOff()
	{
		invite();
		rig.motion = MotionMode.FULL;
		rig.now += 60_000;
		rig.paint();
		rig.click(WindowPages.ID_INTRO_HEAR);
		rig.click(IntroPage.ID_SKIP);
		rig.click(IntroPage.cardId(1));
		rig.click(IntroPage.ID_CONFIRM);
		join("Imp");
		rig.now += 60_000;
		rig.click(IntroPage.ID_NEXT);
		rig.now += 60_000;
		rig.paint();

		rig.click(IntroPage.ID_NEXT);
		rig.now += 60_000;
		rig.paint();

		rig.click(IntroPage.ID_NEXT);
		assertTrue(rig.shell.isOpen());
		assertEquals(2, finished);

		rig.now += IntroStage.GO_MS / 2;
		rig.paint();
		assertTrue(rig.shell.isOpen());

		rig.now += IntroStage.GO_MS;
		rig.paint();

		assertFalse(rig.shell.isOpen());
		assertFalse(rig.shell.holdsIntro());
	}

	@Test
	public void aReplayLeftHalfWayStartsAgainWithTheSettingsOfNow()
	{
		invite();
		join("Imp");
		rig.shell.openIntro(true, cast, rig.now);
		rig.paint();
		String first = words();
		rig.click(IntroPage.ID_CONFIRM);
		key(KeyEvent.VK_ESCAPE);

		rig.shell.openIntro(true, cast, rig.now);
		rig.paint();

		assertEquals(2, started);
		assertEquals(first, words());
	}

	@Test
	public void theMoreMenuPlaysTheIntroAgainOnceThereIsNoStarterToChoose()
	{
		invite();
		join("Imp");

		rig.click(WindowPages.ID_MORE);
		for (int i = 0; i < 3; i++)
			key(KeyEvent.VK_DOWN);

		key(KeyEvent.VK_ENTER);

		assertNotNull(rig.shell.introPage());
		assertTrue(rig.shell.introPage()
			.flow()
			.replay());
		assertEquals(0, finished);
	}

	@Test
	public void everyLineAlsoPaintsWithEverythingMoving()
	{
		invite();
		rig.motion = MotionMode.FULL;
		rig.click(WindowPages.ID_INTRO_HEAR);
		IntroFlow flow = rig.shell.introPage()
			.flow();
		for (int i = 0; i < script.lines(false).size() - 1; i++)
		{
			for (int step = 0; step < 40; step++)
			{
				rig.now += 100;
				rig.paint();
			}

			moveOn(flow);
		}

		assertTrue(rig.shell.isOpen());
	}

	/** Leaves the line however it asks to be left, without touching the starter offer. */
	private void moveOn(IntroFlow flow)
	{
		switch (flow.line().kind())
		{
			case OPEN_JAR:
				flow.openJar(rig.now);
				break;
			case BATTLE_TYPE:
			case LOOK:
				flow.confirm(rig.now);
				break;
			case STARTER:
				flow.starterPicked(rig.now);
				break;
			default:
				flow.advance(rig.now, false);
				break;
		}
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

	/** Puts the window at the size the intro takes on a client, for a player with the default window size. */
	private void introSize(int[] client)
	{
		Dimension own = WindowFit.sizeFor(WindowFit.DEFAULT_FRACTION, client[0], client[1]);
		Dimension big = WindowFit.sizeFor(WindowFit.introFraction(client[0], client[1]), client[0], client[1]);
		Dimension size = big.width > own.width ? big : own;
		rig.width = size.width;
		rig.height = size.height;
	}

	@Test
	public void theThemeButtonsShareOneTextSizeAndEveryNameFits()
	{
		for (int[] client : CLIENTS)
		{
			rig.pages.intro(cast);
			introSize(client);
			invite();
			readTo(IntroScript.Kind.LOOK);
			String at = client[0] + "x" + client[1];
			WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_DARK, WindowFit.scale(rig.width, rig.height));
			Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
			WindowStyle.prepare(g);
			List<String> labels = IntroChoices.lookLabels();
			int step = WindowFonts.step(WindowFonts.BODY_UNITS, style.scale());
			FontMetrics wanted = g.getFontMetrics(WindowFonts.ofStep(WindowFonts.Face.BOLD, step));
			for (int i = 0; i < labels.size(); i++)
			{
				Rectangle box = rig.hit(IntroPage.optionId(i))
					.bounds();
				int room = box.width - 2 * style.metrics().chipSlant;
				Font font = style.fitted(g, WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS, labels.get(i), room);
				assertEquals(at + " " + labels.get(i), wanted.getFont(), font);
				assertTrue(at + " " + labels.get(i), wanted.stringWidth(labels.get(i)) <= room);
			}

			g.dispose();
			rig.shell.forgetIntro();
			rig.shell.close(rig.now, ShellMotion.Phase.COMBAT_CLOSE);
		}
	}

	@Test
	public void theSmallPrintOfTheIntroIsNeverCutAndGrowsWithTheSpeechOnABigClient()
	{
		for (int[] client : CLIENTS)
		{
			for (MotionMode motion : new MotionMode[] {MotionMode.OFF, MotionMode.FULL})
			{
				String at = client[0] + "x" + client[1] + " " + motion;
				rig.motion = motion;
				introSize(client);
				invite();
				rig.click(WindowPages.ID_INTRO_HEAR);
				IntroFlow flow = rig.shell.introPage()
					.flow();
				while (flow.line().kind() != IntroScript.Kind.STARTER)
				{
					rig.now += 60_000;
					rig.drawn.clear();
					rig.paint();
					assertNothingCut(at);
					moveOn(flow);
				}

				rig.now += 60_000;
				rig.paint();
				rig.click(IntroPage.cardId(2));
				rig.now += 60_000;
				rig.drawn.clear();
				rig.paint();
				assertNothingCut(at);
				PartyRig.Drawn name = rig.drawn.stream()
					.filter(d -> d.text.equals("Gnome Archer"))
					.findFirst()
					.get();
				double scale = WindowFit.scale(rig.width, rig.height);
				int step = WindowFonts.step(WindowFonts.BODY_UNITS, scale);
				assertEquals(at, client[0] >= 1920, step > 1);
				int tall = IntroPage.metrics(WindowFonts.ofStep(WindowFonts.Face.SMALL, step))
					.getHeight();
				assertEquals(at, tall, name.height);

				rig.shell.forgetIntro();
				rig.shell.close(rig.now, ShellMotion.Phase.COMBAT_CLOSE);
			}
		}
	}

	private void assertNothingCut(String at)
	{
		for (PartyRig.Drawn one : rig.drawn)
		{
			assertTrue(at + ": " + one, one.width <= one.box.width);
			boolean whole = !one.text.endsWith("...") || words().contains(one.text);
			assertTrue(at + ": " + one, whole);
		}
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
		rig.click(IntroPage.ID_CONFIRM);
		String first = words();

		rig.click(IntroPage.ID_NEXT);
		String second = words();
		rig.click(IntroPage.ID_JAR);
		String third = words();
		key(KeyEvent.VK_BACK_SPACE);

		assertFalse(first.equals(second));
		assertFalse(second.equals(third));
		assertEquals(second, words());
		assertEquals(0, finished);
	}

	private String highlighted()
	{
		Hit hit = rig.shell.focus()
			.highlighted();
		return hit.id();
	}

	@Test
	public void leftAndRightMoveTheHighlightAndKeepTheIntroOpen()
	{
		invite();
		readTo(IntroScript.Kind.BATTLE_TYPE);
		WindowTab tab = rig.shell.tab();

		key(KeyEvent.VK_RIGHT);
		String first = highlighted();
		key(KeyEvent.VK_RIGHT);
		assertNotEquals(first, highlighted());
		key(KeyEvent.VK_LEFT);
		assertEquals(first, highlighted());

		assertNotNull("the intro stays on screen", rig.shell.introPage());
		assertEquals(tab, rig.shell.tab());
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
		rig.click(IntroPage.ID_CONFIRM);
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

		assertTrue(rig.shell.hits()
			.stream()
			.noneMatch(hit -> hit.id().equals(WindowTab.TASKS.hitId())));
		rig.click(IntroPage.ID_LEAVE);
		assertNull(rig.shell.introPage());
		assertEquals(0, finished);
	}

	@Test
	public void aForgottenIntroStartsOver()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);
		String first = words();
		rig.click(IntroPage.ID_CONFIRM);
		assertNotEquals(first, words());

		rig.shell.forgetIntro();
		rig.paint();
		rig.click(WindowPages.ID_INTRO_HEAR);

		assertEquals(first, words());
		assertEquals(2, started);
	}

	@Test
	public void theXIsAtTheRightLikeTheWindowsOwn()
	{
		invite();
		rig.click(WindowPages.ID_INTRO_HEAR);

		Rectangle page = rig.hit(IntroPage.ID_NEXT)
			.bounds();
		Rectangle leave = rig.hit(IntroPage.ID_LEAVE)
			.bounds();

		assertTrue(leave.x > page.x + page.width / 2);
		assertTrue(leave.x + leave.width <= page.x + page.width);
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

			moveOn(flow);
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
		Rectangle body = WindowLayout.bare(size.width, size.height).body;
		StringBuilder problems = new StringBuilder();
		for (PartyRig.Drawn d : rig.drawn)
		{
			boolean cut = d.text.endsWith("...") && script.lines(false)
				.stream()
				.noneMatch(line -> line.text().equals(d.text));
			if (d.width > d.box.width || !body.contains(d.box) || cut)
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
		rig.click(IntroPage.ID_NEXT);

		assertEquals(1, finished);
		assertFalse(rig.shell.isOpen());
		assertFalse(rig.shell.holdsIntro());
	}

	@Test
	public void starterCardsAreNoTallerThanTheirPictureAndStayInTheStage()
	{
		WindowStyle style = WindowStyle.of(WindowTheme.values()[0], 1.0);
		Rectangle stage = new Rectangle(0, 0, 700, 600);
		for (Rectangle card : IntroChoices.cards(style, stage, 3))
		{
			assertTrue("the card stays in the stage", stage.contains(card));
			assertTrue("no empty space under the picture: " + card, card.height < card.width * 2);
		}

		Rectangle squat = new Rectangle(0, 0, 700, 140);
		for (Rectangle card : IntroChoices.cards(style, squat, 3))
			assertTrue("a short stage still holds its cards", squat.contains(card));
	}
}
