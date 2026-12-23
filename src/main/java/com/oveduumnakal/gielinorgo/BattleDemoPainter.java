/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws the {@link BattleDemo}: two tabs, Automatic and Turn based, over one large game view that plays the battle
 * type the pointer or the keys are on, or else the selected one. The view is drawn at a fixed height and as wide as
 * the room allows, then scaled to fit: the player's Imp, a wild Chicken beside its outlined copy, and a pointer acting
 * out the script, with the battle box of a turn based battle beside them. The bubbles over the copy, the bubbles over
 * the Imp and the battle box are drawn by the same painters the game uses, so the demo looks like the real thing, and
 * pictures are drawn at the screen's own size so they stay sharp. With looping motion off the view lists the steps
 * instead. Holds no RuneLite types.
 */
final class BattleDemoPainter
{
	/** The height of the game view before it is scaled to the room; its width follows the room. */
	static final int WORLD_H = 210;

	/** The width of the part of the game view the creatures use; a turn based battle's box sits to its right. */
	static final int SCENE_W = 370;

	/** The narrowest a turn based view is, so the battle box has room beside the creatures. */
	static final int TURN_MIN_W = SCENE_W + 250;

	private static final String MINE = "Imp";
	private static final String FOE = "Chicken";
	private static final String[] TITLES = {"Automatic", "Turn based"};
	private static final double GROUND = 198;
	private static final double LEAD_SIDE = 64;
	private static final double COPY_SIDE = 46;
	private static final double REAL_SIDE = 62;
	private static final double LEAD_HOME_X = 34;
	private static final double LEAD_FIGHT_X = 156;
	private static final double COPY_X = 240;
	private static final double REAL_X = 296;
	private static final double LUNGE_REACH = 14;
	private static final double TAB_WIDTH_UNITS = 150;
	private static final double TAB_HEIGHT_UNITS = 26;
	private static final double OUTLINE = 1.6;
	private static final float LINE_SIZE = 11f;
	private static final float TAG_SIZE = 10f;
	private static final long LINE_FADE_MS = 400;
	private static final long REPLAY_STEP_MS = 50;
	private static final double BOX_MARGIN = 8;
	private static final Point2D REST = new Point2D.Double(130, 60);
	private static final Rectangle VIEW = new Rectangle(0, 0, SCENE_W, WORLD_H);
	private static final Color SKY_TOP = new Color(0x2A3B52);
	private static final Color SKY_LOW = new Color(0x58708A);
	private static final Color GRASS_TOP = new Color(0x55692F);
	private static final Color GRASS_LOW = new Color(0x34431D);
	private static final Color COPY_EDGE = new Color(255, 255, 255, 200);
	private static final Color TAG = new Color(0xFFFF00);
	private static final Species IMP = new Species(MINE, 7, CombatType.SLASH);
	private static final Species CHICKEN = new Species(FOE, 1, CombatType.STAB);
	private static final List<Move> MOVES = Arrays.asList(new Move("swipe", "Swipe", CombatType.SLASH, 1.0, 1.0),
		new Move("flame_lash", "Flame lash", CombatType.MAGIC, 1.3, 0.95));
	private static final FollowerOffer.Member LEAD = new FollowerOffer.Member(0, MINE, "imp", 0, 12,
		BattleDemo.MINE_HP);
	private static final FollowerOffer OFFER = new FollowerOffer.Builder()
		.battle(true)
		.switching(Collections.emptyList())
		.items(Collections.singletonList(new FollowerOffer.Item(ItemType.SMALL_SALVE, 3,
			Collections.singletonList(LEAD))))
		.running(0.7)
		.build();

	private static volatile BufferedImage combatSprite;
	private static final BubblePainter BUBBLES = new BubblePainter(() -> combatSprite);
	private static final Map<BufferedImage, BufferedImage> EDGES = new WeakHashMap<>();
	private static Map<BattleDemo.Spot, Point2D> followerSpots;

	private BattleDemoPainter()
	{
	}

	/**
	 * @param st the style
	 * @param stage the room above the dialog box
	 * @return the two tabs in a row along the top of the stage, automatic first
	 */
	static List<Rectangle> tabs(WindowStyle st, Rectangle stage)
	{
		int gap = Math.max(2, st.metrics().pad / 2);
		int height = tabHeight(st);
		int width = Math.min((stage.width - 3 * gap) / 2, st.px(TAB_WIDTH_UNITS));
		int left = stage.x + (stage.width - 2 * width - gap) / 2;
		List<Rectangle> boxes = new ArrayList<>();
		for (int i = 0; i < 2; i++)
			boxes.add(new Rectangle(left + i * (width + gap), stage.y + gap / 2, width, height));

		return boxes;
	}

	/**
	 * @param st the style
	 * @param stage the room above the dialog box
	 * @return the room under the tabs where the game view and its caption go
	 */
	static Rectangle view(WindowStyle st, Rectangle stage)
	{
		int gap = Math.max(2, st.metrics().pad / 2);
		int top = stage.y + gap / 2 + tabHeight(st) + gap;
		return new Rectangle(stage.x + gap, top, Math.max(0, stage.width - 2 * gap),
			Math.max(0, stage.y + stage.height - gap / 2 - top));
	}

	private static int tabHeight(WindowStyle st)
	{
		return st.px(TAB_HEIGHT_UNITS);
	}

	/**
	 * Paints the tabs and the game view of the type shown.
	 *
	 * @param g the graphics
	 * @param ctx what the frame needs
	 * @param stage the room above the dialog box
	 * @param flow where the intro stands
	 * @param ms how long the shown type's demo has run, in milliseconds
	 * @param cast where moving pictures come from
	 * @param pictures where still pictures are, or null for none
	 * @param text draws the words
	 */
	static void paint(Graphics2D g, PageContext ctx, Rectangle stage, IntroFlow flow, long ms, IntroPage.Cast cast,
		PortraitCache pictures, PageText text)
	{
		WindowStyle st = ctx.style;
		combatSprite = cast == null ? null : cast.combatSprite();
		List<Rectangle> boxes = tabs(st, stage);
		for (int i = 0; i < boxes.size(); i++)
		{
			String id = IntroPage.optionId(i);
			Rectangle2D box = rect(boxes.get(i));
			st.button(g, box, TITLES[i], flow.turnBased() == (i == 1), false, ctx.buttonHover(id), ctx.buttonPress(id));
			if (ctx.focused && id.equals(ctx.highlight))
				st.focusRing(g, st.outline(WindowStyle.Kind.BUTTON, box));
		}

		boolean turnBased = BattleDemo.lit(ctx.highlight, flow.turnBased()) == 1;
		Rectangle room = view(st, stage);
		ThemeColor colour = WindowStyle.rowText(false);
		if (ctx.mode.loops())
			scene(g, ctx, room, turnBased, BattleDemo.at(turnBased, ms), cast, pictures, colour, text);
		else
			list(g, st, room, turnBased, colour, text);
	}

	private static void list(Graphics2D g, WindowStyle st, Rectangle room, boolean turnBased, ThemeColor colour,
		PageText text)
	{
		Font small = st.font(WindowFonts.Face.SMALL, IntroChoices.SMALL_UNITS);
		int row = g.getFontMetrics(small)
			.getHeight();
		int steps = BattleDemo.steps(turnBased);
		int y = room.y + Math.max(0, (room.height - steps * row) / 2);
		for (int i = 0; i < steps; i++)
		{
			text.draw(g, BattleDemo.caption(turnBased, i), new Rectangle(room.x, y, room.width, row), small, colour,
				PageText.Align.CENTER);
			y += row;
		}
	}

	private static void scene(Graphics2D g, PageContext ctx, Rectangle room, boolean turnBased, BattleDemo.Frame frame,
		IntroPage.Cast cast, PortraitCache pictures, ThemeColor colour, PageText text)
	{
		WindowStyle st = ctx.style;
		Font small = st.font(WindowFonts.Face.SMALL, IntroChoices.SMALL_UNITS);
		FontMetrics sm = g.getFontMetrics(small);
		int gap = Math.max(2, st.metrics().pad / 4);
		Rectangle caption = new Rectangle(room.x, room.y + room.height - sm.getHeight(), room.width, sm.getHeight());
		double fitW = room.width;
		double fitH = Math.max(0, caption.y - gap - room.y);
		double k = fitH / WORLD_H;
		double width = k > 0 ? fitW / k : 0;
		double least = turnBased ? TURN_MIN_W : SCENE_W;
		if (width < least)
		{
			k = fitW / least;
			width = least;
		}

		if (k > 0)
		{
			Graphics2D world = (Graphics2D) g.create();
			world.translate(room.x + (fitW - width * k) / 2, room.y + (fitH - WORLD_H * k) / 2);
			world.scale(k, k);
			paintWorld(world, st, ctx.mode, ctx.now, turnBased, frame, cast, pictures, width);
			world.dispose();
		}

		text.draw(g, BattleDemo.caption(turnBased, frame.step), caption, small, colour, PageText.Align.CENTER);
	}

	/**
	 * Paints the game view at its own size, the given width by {@link #WORLD_H}, from its top-left corner. The
	 * creatures keep to a {@link #SCENE_W} wide part of it: in the middle for an automatic battle, and on the left of
	 * a turn based one with the battle box to their right.
	 *
	 * @param g the graphics, already moved and scaled; its state is left as it was
	 * @param st the window's look
	 * @param mode the motion mode
	 * @param now the clock, for the creatures' standing motion
	 * @param turnBased which battle type
	 * @param frame the moment to draw
	 * @param cast where moving pictures come from, or null for none
	 * @param pictures where still pictures are, or null for none
	 * @param width how wide the view is, at least {@link #SCENE_W}, or {@link #TURN_MIN_W} for a turn based battle
	 */
	static void paintWorld(Graphics2D g, WindowStyle st, MotionMode mode, long now, boolean turnBased,
		BattleDemo.Frame frame, IntroPage.Cast cast, PortraitCache pictures, double width)
	{
		Graphics2D w = (Graphics2D) g.create();
		w.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		w.clip(new RoundRectangle2D.Double(0, 0, width, WORLD_H, 14, 14));
		ground(w, width);
		w.translate(Math.max(0, (width - (turnBased ? TURN_MIN_W : SCENE_W)) / 2), 0);
		Font bold = st.font(WindowFonts.Face.BOLD, WindowFonts.SMALL_UNITS);
		BoxPlan box = turnBased ? BoxPlan.of(st, frame) : null;
		Map<BattleDemo.Spot, Point2D> spots = spots(box);
		double leadX = LEAD_HOME_X + (LEAD_FIGHT_X - LEAD_HOME_X) * frame.walk + LUNGE_REACH * frame.mineLunge;
		double leadTop = GROUND - LEAD_SIDE;
		creature(w, cast, pictures, MINE, now, leadX, leadTop, LEAD_SIDE);
		tag(w, bold, MINE + " Lv 12", leadX + LEAD_SIDE / 2, leadTop - 2);
		creature(w, cast, pictures, FOE, now, REAL_X, GROUND - REAL_SIDE, REAL_SIDE);
		copy(w, cast, pictures, now, frame, bold);
		if (fighting(frame))
		{
			bar(w, st, leadX + (LEAD_SIDE - 36) / 2, leadTop - 20, frame.mineHp);
			bar(w, st, COPY_X - LUNGE_REACH * frame.foeLunge + (COPY_SIDE - 36) / 2, GROUND - COPY_SIDE - 20,
				frame.foeHp);
		}

		jar(w, frame, leadX);
		wildBubbles(w, st, mode, frame);
		if (!turnBased)
			followerBubbles(w, st, mode, pictures, frame);

		if (box != null)
			box.paint(w, frame, pointer(frame, spots));

		lines(w, bold, frame, leadX);
		pointer(w, pointer(frame, spots), frame.clicking);
		w.dispose();
	}

	/** Whether the health bars show: from the walk out until the foe is beaten or caught. */
	private static boolean fighting(BattleDemo.Frame frame)
	{
		return frame.walk > 0 && !frame.foeDown && frame.caught <= 0 && frame.jar < 0;
	}

	private static void ground(Graphics2D g, double width)
	{
		double horizon = GROUND - 40;
		g.setPaint(new GradientPaint(0, 0, SKY_TOP, 0, (float) horizon, SKY_LOW));
		g.fill(new Rectangle2D.Double(0, 0, width, horizon));
		g.setPaint(new GradientPaint(0, (float) horizon, GRASS_TOP, 0, WORLD_H, GRASS_LOW));
		g.fill(new Rectangle2D.Double(0, horizon, width, WORLD_H - horizon));
	}

	/** The wild copy: smaller, outlined, with its tag; it lies down when knocked out and shrinks into a jar. */
	private static void copy(Graphics2D g, IntroPage.Cast cast, PortraitCache pictures, long now,
		BattleDemo.Frame frame, Font bold)
	{
		double left = COPY_X - LUNGE_REACH * frame.foeLunge;
		double top = GROUND - COPY_SIDE;
		if (frame.caught < 1.0)
		{
			BufferedImage image = picture(cast, pictures, FOE, now);
			double size = COPY_SIDE * (1.0 - frame.caught);
			double x = left + (COPY_SIDE - size) / 2;
			double y = GROUND - size;
			Graphics2D turned = (Graphics2D) g.create();
			if (frame.foeDown)
				turned.rotate(Math.PI / 2, left + COPY_SIDE / 2, top + COPY_SIDE * 0.65);

			if (frame.caught > 0)
				turned.setComposite(AlphaComposite.SrcOver.derive((float) (1.0 - frame.caught)));

			if (image != null && size > 0)
			{
				BufferedImage edge = edge(image);
				for (int i = 0; i < 8; i++)
				{
					double angle = Math.PI / 4 * i;
					sharp(turned, edge, x + Math.cos(angle) * OUTLINE, y + Math.sin(angle) * OUTLINE, size);
				}

				sharp(turned, image, x, y, size);
			}

			turned.dispose();
		}

		if (frame.caught <= 0)
			tag(g, bold, FOE + " Lv 3", left + COPY_SIDE / 2, top - 2);
	}

	/** The jar: in flight from the player's side to the copy, then sitting where the copy was. */
	private static void jar(Graphics2D g, BattleDemo.Frame frame, double leadX)
	{
		double side = 18;
		double endX = COPY_X + (COPY_SIDE - side) / 2;
		double endY = GROUND - side;
		if (frame.jar >= 0)
		{
			double startX = leadX + LEAD_SIDE / 2;
			double startY = GROUND - LEAD_SIDE;
			double x = startX + (endX - startX) * frame.jar;
			double y = startY + (endY - startY) * frame.jar - Math.sin(Math.PI * frame.jar) * 50;
			JarIcons.draw(g, JarType.BRONZE, x, y, side);
		}
		else if (frame.caught > 0)
		{
			Graphics2D tilted = (Graphics2D) g.create();
			double wobble = frame.caught < 1.0 ? Math.sin(frame.caught * Math.PI * 4) * 0.25 : 0.0;
			tilted.rotate(wobble, endX + side / 2, GROUND);
			JarIcons.draw(tilted, JarType.BRONZE, endX, endY, side);
			tilted.dispose();
		}
	}

	/** The real bubbles over the copy, popping out and going back as the game's do. */
	private static void wildBubbles(Graphics2D g, WindowStyle st, MotionMode mode, BattleDemo.Frame frame)
	{
		if (frame.bubblesOut < 0)
			return;

		BubbleAnchors anchors = anchors();
		BubbleLayout.Arc arc = BubbleLayout.main(anchors, VIEW);
		Point2D origin = new Point2D.Double(anchors.originX(), anchors.originY());
		BubbleKind[] kinds = {BubbleKind.JAR, BubbleKind.BATTLE, BubbleKind.INFO};
		List<BubbleFrame.Disc> discs = new ArrayList<>();
		for (int i = 0; i < kinds.length; i++)
		{
			Tween path = BubbleMotion.appear(0, frame.bubblesOut, i, mode);
			if (frame.bubblesBack >= 0)
			{
				path = BubbleMotion.retract(path.value(frame.bubblesBack), frame.bubblesBack, i, mode)
					.continuing(path, frame.bubblesBack);
			}

			double t = path.value(frame.ms);
			if (t <= 0)
				continue;

			double hover = hoverOf(frame, i);
			Point2D at = BubbleMotion.position(origin, arc.rest(i), BubbleMotion.bend(i, arc.radius()), t, mode);
			double scale = BubbleMotion.scale(t, mode) * BubbleMotion.hoverScale(hover, mode);
			double pulse = i == 0 && frame.foeDown ? BubbleMotion.pulse(frame.ms, mode) : 0.0;
			BubbleFlight flight = BubbleFlight.of(origin, arc.rest(i), BubbleMotion.bend(i, arc.radius()), path,
				frame.ms, mode);
			discs.add(new BubbleFrame.Disc(kinds[i], at.getX(), at.getY() - BubbleMotion.hoverLift(hover, mode),
				arc.radius(), scale, BubbleMotion.alpha(t, mode), hover, i == 0 ? JarType.BRONZE : null,
				i == 0 ? 10 : 0, false, false, pulse, false)
				.flying(flight));
		}

		if (!discs.isEmpty())
			BUBBLES.paint(g, new BubbleFrame(discs, null, 0, false), st, frame.ms);
	}

	/** @return how hovered a wild bubble is: the one the pointer rests on grows in over the hover time */
	private static double hoverOf(BattleDemo.Frame frame, int index)
	{
		BattleDemo.Spot on = index == 0 ? BattleDemo.Spot.JAR_BUBBLE : BattleDemo.Spot.BATTLE_BUBBLE;
		if (index == 2 || frame.to != on || frame.resting < 0)
			return 0.0;

		return Math.min(1.0, frame.resting / (double) BubbleMotion.HOVER_MS);
	}

	/**
	 * The real bubbles over the player's creature in an automatic battle: the run of the pointer up to now is played
	 * into them, with the clicks on Item and the salve, so they pop out, open the bag and fly back as in the game.
	 */
	private static void followerBubbles(Graphics2D g, WindowStyle st, MotionMode mode, PortraitCache pictures,
		BattleDemo.Frame frame)
	{
		long from = BattleDemo.LEAD_ON - 600;
		long until = BattleDemo.LEAD_OFF + FollowerBubbles.CLOSE_MS + BubbleMotion.RETRACT_MS
			+ 2 * BubbleMotion.RETRACT_STAGGER_MS + 200;
		if (frame.ms < from || frame.ms > until)
			return;

		FollowerBubbles bubbles = new FollowerBubbles();
		bubbles.motion(mode);
		boolean item = false;
		boolean salve = false;
		Map<BattleDemo.Spot, Point2D> spots = spots(null);
		long t = from;
		while (true)
		{
			Point2D at = pointer(BattleDemo.at(false, t), spots);
			bubbles.tick(t, OFFER, head(), onLead(at), new double[] {at.getX(), at.getY()}, VIEW);
			if (!item && t >= BattleDemo.ITEM_CLICK)
			{
				item = true;
				bubbles.press(at.getX(), at.getY(), MouseEvent.BUTTON1);
			}

			if (!salve && t >= BattleDemo.SALVE_CLICK)
			{
				salve = true;
				bubbles.press(at.getX(), at.getY(), MouseEvent.BUTTON1);
			}

			if (t >= frame.ms)
				break;

			t = Math.min(frame.ms, t + REPLAY_STEP_MS);
		}

		Point2D at = pointer(frame, spots);
		new FollowerBubblePainter(pictures).paint(g, bubbles.frames(frame.ms), bubbles.at(at.getX(), at.getY()), st);
	}

	private static double[] head()
	{
		return new double[] {LEAD_FIGHT_X + LEAD_SIDE / 2, GROUND - LEAD_SIDE};
	}

	private static boolean onLead(Point2D at)
	{
		return new Rectangle2D.Double(LEAD_FIGHT_X, GROUND - LEAD_SIDE, LEAD_SIDE, LEAD_SIDE).contains(at);
	}

	private static BubbleAnchors anchors()
	{
		double middle = COPY_X + COPY_SIDE / 2;
		return new BubbleAnchors(middle, GROUND - COPY_SIDE / 2, middle, GROUND - COPY_SIDE - 6);
	}

	/** @return where each place the pointer goes is, for this panel */
	private static Map<BattleDemo.Spot, Point2D> spots(BoxPlan box)
	{
		Map<BattleDemo.Spot, Point2D> spots = new EnumMap<>(BattleDemo.Spot.class);
		spots.put(BattleDemo.Spot.REST, REST);
		BubbleAnchors anchors = anchors();
		BubbleLayout.Arc arc = BubbleLayout.main(anchors, VIEW);
		spots.put(BattleDemo.Spot.COPY, new Point2D.Double(anchors.originX(), anchors.originY()));
		spots.put(BattleDemo.Spot.JAR_BUBBLE, arc.rest(0));
		spots.put(BattleDemo.Spot.BATTLE_BUBBLE, arc.rest(1));
		spots.put(BattleDemo.Spot.LEAD, new Point2D.Double(LEAD_FIGHT_X + LEAD_SIDE / 2, GROUND - LEAD_SIDE / 2));
		spots.putAll(followerSpots());
		if (box != null)
			spots.putAll(box.spots());

		return spots;
	}

	/** @return where the Item bubble and the salve sit once the bubbles over the player's creature are open */
	private static synchronized Map<BattleDemo.Spot, Point2D> followerSpots()
	{
		if (followerSpots != null)
			return followerSpots;

		Map<BattleDemo.Spot, Point2D> found = new EnumMap<>(BattleDemo.Spot.class);
		double[] on = {LEAD_FIGHT_X + LEAD_SIDE / 2, GROUND - LEAD_SIDE / 2};
		FollowerBubbles bubbles = new FollowerBubbles();
		bubbles.tick(0, OFFER, head(), true, on, VIEW);
		bubbles.tick(FollowerBubbles.OPEN_MS, OFFER, head(), true, on, VIEW);
		FollowerBubbles.Dot item = dot(bubbles, FollowerBubbles.Kind.ITEM);
		if (item != null)
		{
			found.put(BattleDemo.Spot.ITEM_DOT, new Point2D.Double(item.x(), item.y()));
			bubbles.press(item.x(), item.y(), MouseEvent.BUTTON1);
			bubbles.tick(FollowerBubbles.OPEN_MS + 1, OFFER, head(), false, new double[] {item.x(), item.y()}, VIEW);
			FollowerBubbles.Dot salve = dot(bubbles, FollowerBubbles.Kind.POTION);
			if (salve != null)
				found.put(BattleDemo.Spot.SALVE_DOT, new Point2D.Double(salve.x(), salve.y()));
		}

		followerSpots = found;
		return found;
	}

	private static FollowerBubbles.Dot dot(FollowerBubbles bubbles, FollowerBubbles.Kind kind)
	{
		for (FollowerBubbles.Dot dot : bubbles.dots())
		{
			if (dot.kind() == kind)
				return dot;
		}

		return null;
	}

	/** @return where the pointer is in this frame: along the way from one place to the next */
	private static Point2D pointer(BattleDemo.Frame frame, Map<BattleDemo.Spot, Point2D> spots)
	{
		Point2D from = spots.getOrDefault(frame.from, REST);
		Point2D to = spots.getOrDefault(frame.to, REST);
		return new Point2D.Double(from.getX() + (to.getX() - from.getX()) * frame.travel,
			from.getY() + (to.getY() - from.getY()) * frame.travel);
	}

	/** Draws the pointer: an arrow, with a ring while it clicks. */
	private static void pointer(Graphics2D g, Point2D at, boolean clicking)
	{
		Graphics2D p = (Graphics2D) g.create();
		p.translate(at.getX(), at.getY());
		if (clicking)
		{
			p.setColor(new Color(255, 255, 255, 170));
			p.setStroke(new BasicStroke(2f));
			p.draw(new Ellipse2D.Double(-9, -9, 18, 18));
		}

		Path2D arrow = new Path2D.Double();
		arrow.moveTo(0, 0);
		arrow.lineTo(0, 17);
		arrow.lineTo(4.5, 13);
		arrow.lineTo(7.5, 19.5);
		arrow.lineTo(10, 18.5);
		arrow.lineTo(7, 12);
		arrow.lineTo(12.5, 12);
		arrow.closePath();
		p.setColor(Color.WHITE);
		p.fill(arrow);
		p.setColor(Color.BLACK);
		p.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		p.draw(arrow);
		p.dispose();
	}

	/** The battle lines floating up over the creature they are about, fading at the end. */
	private static void lines(Graphics2D g, Font bold, BattleDemo.Frame frame, double leadX)
	{
		Font font = bold.deriveFont(LINE_SIZE);
		FontMetrics fm = g.getFontMetrics(font);
		for (BattleDemo.Line line : frame.lines)
		{
			double middle = line.overFoe ? COPY_X + COPY_SIDE / 2 : leadX + LEAD_SIDE / 2;
			double top = line.overFoe ? GROUND - LEAD_SIDE : GROUND - LEAD_SIDE - fm.getHeight();
			int width = fm.stringWidth(line.text);
			double x = Math.max(4, Math.min(SCENE_W - 4 - width, middle - width / 2.0));
			double y = top - 30 - line.age * 0.005;
			long left = BattleDemo.LINE_MS - line.age;
			float alpha = left >= LINE_FADE_MS ? 1f : Math.max(0f, left / (float) LINE_FADE_MS);
			Graphics2D t = (Graphics2D) g.create();
			t.setComposite(AlphaComposite.SrcOver.derive(alpha));
			t.setFont(font);
			t.setColor(Color.BLACK);
			t.drawString(line.text, (float) x + 1, (float) y + 1);
			t.setColor(line.tone.color());
			t.drawString(line.text, (float) x, (float) y);
			t.dispose();
		}
	}

	private static void tag(Graphics2D g, Font bold, String words, double middle, double bottom)
	{
		Graphics2D t = (Graphics2D) g.create();
		Font font = bold.deriveFont(TAG_SIZE);
		t.setFont(font);
		int width = t.getFontMetrics()
			.stringWidth(words);
		float x = (float) (middle - width / 2.0);
		t.setColor(Color.BLACK);
		t.drawString(words, x + 1, (float) bottom + 1);
		t.setColor(TAG);
		t.drawString(words, x, (float) bottom);
		t.dispose();
	}

	private static void bar(Graphics2D g, WindowStyle st, double x, double y, double share)
	{
		st.hpBar(g, new Rectangle2D.Double(x, y, 36, 5), share);
	}

	private static void creature(Graphics2D g, IntroPage.Cast cast, PortraitCache pictures, String name, long now,
		double x, double y, double side)
	{
		BufferedImage image = picture(cast, pictures, name, now);
		if (image != null)
			sharp(g, image, x, y, side);
	}

	/**
	 * Draws a picture scaled straight to the size it lands at on the screen, so it is resampled once and stays sharp
	 * however far the view is scaled. A turned view cannot be drawn that way and is drawn through its turn instead.
	 * No scaled copy is kept: a creature's loop has many pictures, and the copies outlived the intro (#580).
	 */
	private static void sharp(Graphics2D g, BufferedImage image, double x, double y, double side)
	{
		AffineTransform t = g.getTransform();
		if (t.getShearX() != 0 || t.getShearY() != 0)
		{
			PortraitFrame.scaled(g, image, x, y, side);
			return;
		}

		Point2D at = t.transform(new Point2D.Double(x, y), null);
		Graphics2D d = (Graphics2D) g.create();
		d.setTransform(new AffineTransform());
		PortraitFrame.scaled(d, image, at.getX(), at.getY(), side * t.getScaleX());
		d.dispose();
	}

	private static BufferedImage picture(IntroPage.Cast cast, PortraitCache pictures, String name, long now)
	{
		IdleStrip moving = cast == null ? null : cast.creature(name, 0);
		if (moving != null)
			return moving.at(now);

		return pictures == null ? null : pictures.image(name, 0);
	}

	/** @return the picture's shape in the outline colour, kept per picture since a loop shows the same few */
	private static synchronized BufferedImage edge(BufferedImage image)
	{
		BufferedImage made = EDGES.get(image);
		if (made != null)
			return made;

		if (EDGES.size() > 64)
			EDGES.clear();

		made = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D s = made.createGraphics();
		s.drawImage(image, 0, 0, null);
		s.setComposite(AlphaComposite.SrcIn);
		s.setColor(COPY_EDGE);
		s.fillRect(0, 0, image.getWidth(), image.getHeight());
		s.dispose();
		EDGES.put(image, made);
		return made;
	}

	private static Rectangle2D rect(Rectangle r)
	{
		return new Rectangle2D.Double(r.x, r.y, r.width, r.height);
	}

	/** The real battle box of a turn based battle, fed a made-up battle and placed at the top of the view. */
	private static final class BoxPlan
	{
		private final BattleControlsModel model;
		private final WindowStyle style;
		private final double scale;
		private final double x;
		private final double y;
		private final Map<BattleDemo.Spot, Point2D> spots = new EnumMap<>(BattleDemo.Spot.class);

		private BoxPlan(BattleControlsModel model, WindowStyle style, double scale, double x, double y)
		{
			this.model = model;
			this.style = style;
			this.scale = scale;
			this.x = x;
			this.y = y;
		}

		static BoxPlan of(WindowStyle st, BattleDemo.Frame frame)
		{
			WindowStyle style = WindowStyle.of(st.theme(), 1.0);
			BattleControlsModel model = model(frame);
			BattleControlsModel.Layout layout = model.layout(style);
			double roomW = TURN_MIN_W - SCENE_W - BOX_MARGIN;
			double roomH = WORLD_H - 2 * BOX_MARGIN;
			double scale = Math.min(roomW / layout.size.width, roomH / layout.size.height);
			double x = SCENE_W + (roomW - layout.size.width * scale) / 2;
			double y = BOX_MARGIN + (roomH - layout.size.height * scale) / 2;
			BoxPlan plan = new BoxPlan(model, style, scale, x, y);
			plan.note(BattleDemo.Spot.ATTACK_BUTTON, model.hits(), BattleControlsModel.ID_ATTACK);
			plan.note(BattleDemo.Spot.CATCH_BUTTON, model.hits(), BattleControlsModel.ID_CATCH);
			BattleControlsModel moves = model(frame);
			moves.layout(style);
			press(moves, BattleControlsModel.ID_ATTACK);
			moves.layout(style);
			plan.note(BattleDemo.Spot.MOVE_BUTTON, moves.hits(), BattleControlsModel.MOVE_PREFIX + 1);
			if (frame.moves)
			{
				press(model, BattleControlsModel.ID_ATTACK);
				model.layout(style);
			}

			return plan;
		}

		private static BattleControlsModel model(BattleDemo.Frame frame)
		{
			BattleControlsModel model = new BattleControlsModel(choice ->
			{
			});
			Combatant mine = new Combatant(IMP, 12, frame.mineHp).moves(MOVES);
			Combatant foe = new Combatant(CHICKEN, 3, frame.foeHp);
			List<BattleView.Option> self = Collections.singletonList(new BattleView.Option(0, MINE, 12,
				frame.mineHp));
			List<BattleView.ItemOption> items = Collections.singletonList(
				new BattleView.ItemOption(ItemType.SMALL_SALVE, 3, self));
			int seconds = (int) Math.ceil(frame.timeLeft * 10);
			model.show(new BattleView(mine, foe, false, true, JarType.BRONZE, 10, seconds, frame.timeLeft,
				Collections.emptyList(), items), BattleControlsModel.Keys.NONE);
			return model;
		}

		private static void press(BattleControlsModel model, String id)
		{
			for (Hit hit : model.hits())
			{
				if (hit.id().equals(id))
				{
					Rectangle b = hit.bounds();
					model.onPressed(b.x + b.width / 2, b.y + b.height / 2, MouseEvent.BUTTON1);
					model.onReleased(b.x + b.width / 2, b.y + b.height / 2, MouseEvent.BUTTON1);
					return;
				}
			}
		}

		private void note(BattleDemo.Spot spot, List<Hit> hits, String id)
		{
			for (Hit hit : hits)
			{
				if (hit.id().equals(id))
				{
					Rectangle b = hit.bounds();
					spots.put(spot, new Point2D.Double(x + (b.x + b.width / 2.0) * scale,
						y + (b.y + b.height / 2.0) * scale));
				}
			}
		}

		Map<BattleDemo.Spot, Point2D> spots()
		{
			return spots;
		}

		void paint(Graphics2D g, BattleDemo.Frame frame, Point2D pointer)
		{
			if (frame.box <= 0)
				return;

			int px = (int) Math.round((pointer.getX() - x) / scale);
			int py = (int) Math.round((pointer.getY() - y) / scale);
			model.onMoved(px, py);
			if (frame.clicking)
				model.onPressed(px, py, MouseEvent.BUTTON1);

			BattleControlsModel.Layout layout = model.layout(style);
			Graphics2D b = (Graphics2D) g.create();
			b.translate(x, y);
			b.scale(scale, scale);
			b.setComposite(AlphaComposite.SrcOver.derive((float) frame.box));
			new BattleControlsPainter((words, width, height, room) ->
			{
			}).paint(b, style, model, layout);
			b.dispose();
		}
	}
}
