/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Tests the model and painting of the bubbles over the follower. */
public class FollowerBubblesTest
{
	private static final double[] HEAD = {400, 300};
	private static final double[] AWAY = {20, 20};
	private static final double[] BODY = {400, 320};
	private static final Rectangle VIEW = new Rectangle(0, 0, 800, 600);

	private static final FollowerOffer.Member BOB = new FollowerOffer.Member(1, "Bob", "goblin", 0, 12, 0.5);
	private static final FollowerOffer.Member EVE = new FollowerOffer.Member(2, "Eve", "chicken", 0, 7, 1.0);

	private static FollowerOffer everything()
	{
		return new FollowerOffer.Builder()
				.battle(true)
				.switching(Arrays.asList(BOB, EVE))
				.items(Arrays.asList(
						new FollowerOffer.Item(ItemType.SMALL_SALVE, 3, Arrays.asList(BOB, EVE)),
						new FollowerOffer.Item(ItemType.ANTIDOTE, 1, Collections.emptyList())))
				.running(0.7)
				.build();
	}

	private static FollowerBubbles opened(FollowerOffer offer)
	{
		FollowerBubbles bubbles = new FollowerBubbles();
		bubbles.tick(0, offer, HEAD, true, BODY, VIEW);
		bubbles.tick(FollowerBubbles.OPEN_MS, offer, HEAD, true, BODY, VIEW);
		return bubbles;
	}

	private static FollowerBubbles.Dot dot(FollowerBubbles bubbles, FollowerBubbles.Kind kind)
	{
		return bubbles.dots()
				.stream()
				.filter(d -> d.kind() == kind)
				.findFirst()
				.orElse(null);
	}

	private static FollowerBubbles.Action press(FollowerBubbles bubbles, FollowerBubbles.Kind kind, int button)
	{
		FollowerBubbles.Dot at = dot(bubbles, kind);
		return bubbles.press(at.x(), at.y(), button);
	}

	@Test
	public void theBubblesComeOutOnlyAfterThePointerRestsOnTheFollower()
	{
		FollowerBubbles bubbles = new FollowerBubbles();
		bubbles.tick(0, everything(), HEAD, true, BODY, VIEW);
		assertFalse(bubbles.open());
		bubbles.tick(FollowerBubbles.OPEN_MS - 1, everything(), HEAD, true, BODY, VIEW);
		assertFalse(bubbles.open());
		bubbles.tick(FollowerBubbles.OPEN_MS, everything(), HEAD, true, BODY, VIEW);
		assertTrue(bubbles.open());
		assertEquals(3, bubbles.dots().size());
	}

	@Test
	public void theyGoBackAMomentAfterThePointerLeaves()
	{
		FollowerBubbles bubbles = opened(everything());
		bubbles.tick(1000, everything(), HEAD, false, AWAY, VIEW);
		assertTrue(bubbles.open());
		bubbles.tick(1000 + FollowerBubbles.CLOSE_MS, everything(), HEAD, false, AWAY, VIEW);
		assertFalse(bubbles.open());
		assertTrue(bubbles.dots().isEmpty());
	}

	@Test
	public void theyHoldStillWhileThePointerIsOnOne()
	{
		FollowerBubbles bubbles = opened(everything());
		FollowerBubbles.Dot run = dot(bubbles, FollowerBubbles.Kind.RUN);
		double[] on = {run.x(), run.y()};

		bubbles.tick(1000, everything(), new double[] {500, 300}, false, on, VIEW);

		assertEquals(run.x(), dot(bubbles, FollowerBubbles.Kind.RUN).x(), 0.0);
	}

	@Test
	public void switchComesFirstOnTheLeftAndRunLast()
	{
		FollowerBubbles bubbles = opened(everything());
		double swap = dot(bubbles, FollowerBubbles.Kind.SWITCH).x();
		double item = dot(bubbles, FollowerBubbles.Kind.ITEM).x();
		double run = dot(bubbles, FollowerBubbles.Kind.RUN).x();
		assertTrue(swap < item);
		assertTrue(item < run);
	}

	@Test
	public void aClickOnSwitchInBattleAsksWhichCreatureAndBringsThatOneIn()
	{
		for (int button : new int[] {FollowerBubbles.LEFT, FollowerBubbles.RIGHT})
		{
			FollowerBubbles bubbles = opened(everything());

			assertEquals(FollowerBubbles.Action.Type.NONE,
					press(bubbles, FollowerBubbles.Kind.SWITCH, button).type());
			FollowerBubbles.Dot eve = bubbles.dots()
					.stream()
					.filter(d -> d.member() == EVE)
					.findFirst()
					.orElse(null);
			FollowerBubbles.Action swap = bubbles.press(eve.x(), eve.y(), FollowerBubbles.LEFT);
			assertEquals(FollowerBubbles.Action.Type.SWITCH, swap.type());
			assertEquals(EVE.index(), swap.index());
		}
	}

	@Test
	public void runRuns()
	{
		FollowerBubbles bubbles = opened(everything());

		assertEquals(FollowerBubbles.Action.Type.RUN,
				press(bubbles, FollowerBubbles.Kind.RUN, FollowerBubbles.LEFT).type());
	}

	@Test
	public void outOfBattleALeftClickOnSwitchOpensTheList()
	{
		FollowerOffer offer = new FollowerOffer.Builder()
				.switching(Arrays.asList(BOB, EVE))
				.build();
		FollowerBubbles bubbles = opened(offer);

		assertEquals(FollowerBubbles.Action.Type.NONE,
				press(bubbles, FollowerBubbles.Kind.SWITCH, FollowerBubbles.LEFT).type());
		assertEquals(3, bubbles.dots().size());
		FollowerBubbles.Action chosen = press(bubbles, FollowerBubbles.Kind.MEMBER, FollowerBubbles.LEFT);
		assertEquals(FollowerBubbles.Action.Type.SWITCH, chosen.type());
	}

	@Test
	public void anItemThatHelpsSeveralAsksWhich()
	{
		FollowerBubbles bubbles = opened(everything());
		assertEquals("a click only opens the bag", FollowerBubbles.Action.Type.NONE,
				press(bubbles, FollowerBubbles.Kind.ITEM, FollowerBubbles.LEFT).type());
		assertEquals(5, bubbles.dots().size());

		assertEquals(FollowerBubbles.Action.Type.NONE,
				press(bubbles, FollowerBubbles.Kind.POTION, FollowerBubbles.LEFT).type());
		FollowerBubbles.Action used = press(bubbles, FollowerBubbles.Kind.MEMBER, FollowerBubbles.LEFT);

		assertEquals(FollowerBubbles.Action.Type.ITEM, used.type());
		assertEquals(ItemType.SMALL_SALVE, used.item());
		assertEquals(1, used.index());
	}

	@Test
	public void restingOnABubbleOpensItsCluster()
	{
		FollowerBubbles bubbles = opened(everything());
		FollowerBubbles.Dot swap = dot(bubbles, FollowerBubbles.Kind.SWITCH);
		double[] on = {swap.x(), swap.y()};

		bubbles.tick(1000, everything(), HEAD, false, on, VIEW);
		bubbles.tick(1000 + FollowerBubbles.CLUSTER_MS, everything(), HEAD, false, on, VIEW);

		assertEquals(5, bubbles.dots().size());
	}

	@Test
	public void nothingIsAskedWhileNoChoiceIsOpen()
	{
		FollowerOffer waiting = new FollowerOffer.Builder()
				.battle(false)
				.switching(Arrays.asList(BOB))
				.running(0.5)
				.build();
		FollowerBubbles bubbles = opened(waiting);

		for (FollowerBubbles.Dot dot : bubbles.dots())
		{
			assertFalse(dot.enabled());
			assertEquals(FollowerBubbles.Action.Type.NONE,
					bubbles.press(dot.x(), dot.y(), FollowerBubbles.LEFT).type());
			assertTrue(bubbles.tip(dot).contains("wait for your turn"));
		}
	}

	@Test
	public void theWholeGroupStaysInsideTheViewport()
	{
		FollowerBubbles bubbles = new FollowerBubbles();
		double[] corner = {5, 20};
		bubbles.tick(0, everything(), corner, true, corner, VIEW);
		bubbles.tick(FollowerBubbles.OPEN_MS, everything(), corner, true, corner, VIEW);

		for (FollowerBubbles.Dot dot : bubbles.dots())
		{
			assertTrue(dot.x() - dot.radius() >= 0);
			assertTrue(dot.y() - dot.radius() >= 0);
		}
	}

	@Test
	public void theBubblesPaintInBothLooks()
	{
		FollowerBubbles bubbles = opened(everything());
		press(bubbles, FollowerBubbles.Kind.ITEM, FollowerBubbles.RIGHT);
		List<FollowerBubbles.Dot> dots = bubbles.dots();
		for (WindowTheme theme : new WindowTheme[] {WindowTheme.RUNELITE_DARK, WindowTheme.RUNELITE_GLASS})
		{
			BufferedImage canvas = new BufferedImage(800, 600, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = canvas.createGraphics();
			new FollowerBubblePainter(null).paint(g, dots, dots.get(0), WindowStyle.of(theme, 1.0));
			g.dispose();
			for (FollowerBubbles.Dot dot : dots)
				assertTrue(canvas.getRGB((int) dot.x(), (int) dot.y()) >>> 24 != 0);
		}
	}

	private static FollowerBubbles popping()
	{
		FollowerBubbles bubbles = new FollowerBubbles();
		bubbles.motion(MotionMode.FULL);
		bubbles.tick(0, everything(), HEAD, true, BODY, VIEW);
		bubbles.tick(FollowerBubbles.OPEN_MS, everything(), HEAD, true, BODY, VIEW);
		return bubbles;
	}

	@Test
	public void theBubblesPopOutOneAfterAnotherLikeTheWildOnes()
	{
		FollowerBubbles bubbles = popping();
		long start = FollowerBubbles.OPEN_MS;

		List<FollowerBubbles.Dot> early = bubbles.frames(start + 50);
		List<FollowerBubbles.Dot> done = bubbles.frames(start + BubbleMotion.APPEAR_MS + 3 * BubbleMotion.STAGGER_MS);

		FollowerBubbles.Dot first = early.get(0);
		FollowerBubbles.Dot third = early.get(2);
		FollowerBubbles.Dot landed = done.get(0);
		assertTrue("starts small", first.scale() < 0.8);
		assertTrue("the next one has barely started", third.scale() < first.scale());
		assertEquals(1.0, landed.scale(), 1e-9);
		assertEquals(1.0, landed.alpha(), 1e-9);
		assertEquals("lands on its resting place", dot(bubbles, FollowerBubbles.Kind.SWITCH).x(), landed.x(), 1e-9);
		assertTrue("flies in from the follower", first.y() > landed.y());
		assertNotNull("in shards in a Tessellation look", first.flight());
		assertNull("and whole once it is out", landed.flight());
	}

	@Test
	public void aBubbleThatIsStillPoppingOutCannotBePressedYet()
	{
		FollowerBubbles bubbles = popping();
		bubbles.tick(FollowerBubbles.OPEN_MS + 1, everything(), HEAD, true, BODY, VIEW);

		assertEquals(0, bubbles.reachable().size());

		bubbles.tick(FollowerBubbles.OPEN_MS + 2000, everything(), HEAD, true, BODY, VIEW);

		assertEquals(3, bubbles.reachable().size());
	}

	@Test
	public void theyFlyBackBeforeTheyAreAway()
	{
		FollowerBubbles bubbles = popping();
		long settled = FollowerBubbles.OPEN_MS + 2000;
		bubbles.tick(settled, everything(), HEAD, true, BODY, VIEW);
		bubbles.tick(settled + 1, everything(), HEAD, false, AWAY, VIEW);
		long gone = settled + 1 + FollowerBubbles.CLOSE_MS;

		bubbles.tick(gone, everything(), HEAD, false, AWAY, VIEW);

		assertTrue("still drawn while they fly back", bubbles.open());
		assertEquals("and cannot be pressed", 0, bubbles.reachable().size());
		bubbles.tick(gone + 2000, everything(), HEAD, false, AWAY, VIEW);
		assertFalse(bubbles.open());
	}

	@Test
	public void withAnimationsOffTheyAreSimplyThere()
	{
		FollowerBubbles bubbles = opened(everything());

		List<FollowerBubbles.Dot> drawn = bubbles.frames(FollowerBubbles.OPEN_MS);

		assertEquals(1.0, drawn.get(0).scale(), 1e-9);
		assertEquals(3, bubbles.reachable().size());
	}

	@Test
	public void theCreaturesOpenAsAHoneycombRoundTheSwitchBubbleLikeTheJars()
	{
		FollowerOffer offer = new FollowerOffer.Builder()
				.switching(Arrays.asList(BOB, EVE, new FollowerOffer.Member(3, "Cy", "rat", 0, 5, 1.0)))
				.items(Arrays.asList(new FollowerOffer.Item(ItemType.SMALL_SALVE, 3, Arrays.asList(BOB))))
				.running(0.7)
				.build();
		FollowerBubbles bubbles = opened(offer);
		press(bubbles, FollowerBubbles.Kind.SWITCH, FollowerBubbles.LEFT);
		FollowerBubbles.Dot owner = dot(bubbles, FollowerBubbles.Kind.SWITCH);
		List<FollowerBubbles.Dot> members = new ArrayList<>();
		for (FollowerBubbles.Dot each : bubbles.dots())
		{
			if (each.kind() == FollowerBubbles.Kind.MEMBER)
				members.add(each);
		}

		assertEquals(3, members.size());
		double nearest = Double.MAX_VALUE;
		for (FollowerBubbles.Dot each : members)
		{
			nearest = Math.min(nearest, Math.hypot(each.x() - owner.x(), each.y() - owner.y()));
			for (FollowerBubbles.Dot main : bubbles.dots())
			{
				if (main.kind() != FollowerBubbles.Kind.MEMBER)
					assertTrue(Math.hypot(each.x() - main.x(), each.y() - main.y()) >= 2 * BubbleLayout.MAIN_RADIUS);
			}
		}

		assertEquals(BubbleLayout.CLUSTER_SPACING, nearest, 0.5);
		for (int i = 0; i < members.size(); i++)
		{
			for (int j = i + 1; j < members.size(); j++)
			{
				FollowerBubbles.Dot one = members.get(i);
				FollowerBubbles.Dot two = members.get(j);
				double across = one.x() - two.x();
				double down = one.y() - two.y();
				assertTrue(Math.hypot(across, down) >= BubbleLayout.CLUSTER_SPACING - 0.5);
			}
		}
	}

	@Test
	public void aModelWithNoOfferDrawsNothingAndDoesNotThrow()
	{
		FollowerBubbles bubbles = new FollowerBubbles();
		assertTrue(bubbles.frames(0).isEmpty());
		assertTrue(bubbles.reachable().isEmpty());
		assertNull(bubbles.at(BODY[0], BODY[1]));
		assertEquals(FollowerBubbles.Action.Type.NONE, bubbles.press(BODY[0], BODY[1], FollowerBubbles.LEFT).type());
	}

	@Test
	public void aHiddenModelDrawsNothingAndDoesNotThrow()
	{
		FollowerBubbles bubbles = opened(everything());
		bubbles.hide();
		assertTrue(bubbles.frames(FollowerBubbles.OPEN_MS).isEmpty());
		assertTrue(bubbles.reachable().isEmpty());
		assertNull(bubbles.at(BODY[0], BODY[1]));
	}

	@Test
	public void drawingEveryFrameThroughAWholeOpenAndCloseNeverThrows()
	{
		FollowerOffer offer = everything();
		FollowerBubbles bubbles = new FollowerBubbles();
		bubbles.motion(MotionMode.FULL);
		long now = 0;
		for (; now < 6000; now += 16)
		{
			boolean over = now < 3000;
			bubbles.tick(now, offer, HEAD, over, over ? BODY : AWAY, VIEW);
			bubbles.frames(now);
			bubbles.reachable();
			bubbles.at(AWAY[0], AWAY[1]);
		}

		assertFalse(bubbles.open());
		assertTrue(bubbles.frames(now).isEmpty());
	}

	@Test
	public void thePotionsOpenAboveTheItemBubbleNotOverSwitch()
	{
		FollowerOffer offer = new FollowerOffer.Builder()
				.switching(Arrays.asList(BOB, EVE))
				.items(Arrays.asList(
						new FollowerOffer.Item(ItemType.SMALL_SALVE, 3, Arrays.asList(BOB)),
						new FollowerOffer.Item(ItemType.ANTIDOTE, 1, Arrays.asList(EVE))))
				.running(0.7)
				.build();
		FollowerBubbles bubbles = opened(offer);
		press(bubbles, FollowerBubbles.Kind.ITEM, FollowerBubbles.LEFT);
		FollowerBubbles.Dot owner = dot(bubbles, FollowerBubbles.Kind.ITEM);
		FollowerBubbles.Dot first = dot(bubbles, FollowerBubbles.Kind.POTION);
		assertEquals(owner.x(), first.x(), BubbleLayout.CLUSTER_SPACING);
		assertTrue(first.y() < owner.y() - BubbleLayout.CLUSTER_SPACING / 2);
		for (FollowerBubbles.Dot each : bubbles.dots())
		{
			if (each.kind() == FollowerBubbles.Kind.POTION)
				assertTrue(each.y() < owner.y());
		}
	}
}
