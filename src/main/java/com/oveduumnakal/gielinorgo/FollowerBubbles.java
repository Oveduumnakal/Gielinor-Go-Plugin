/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The bubbles over the player's own follower: Switch, Item and Run, with a cluster that opens from Switch or Item.
 * They come out when the pointer rests on the follower, stay while it is on them or on the follower, and go back a
 * moment after it leaves. While the pointer is on a bubble they hold still, so a walking follower does not carry
 * them away. They pop out one after another along a curve from the follower, as the wild creature's bubbles do, and
 * go back the same way ({@link #frames(long)}); {@link #dots()} gives where they rest. Times are milliseconds and
 * places are canvas pixels. Holds no RuneLite types.
 */
final class FollowerBubbles
{
	/** How long the pointer rests on the follower before the bubbles come out; short, so walking past opens none. */
	static final long OPEN_MS = 250;

	/** How long the pointer may stay away before the bubbles go back. */
	static final long CLOSE_MS = 400;

	/** How long the pointer rests on Switch or Item before its cluster opens. */
	static final long CLUSTER_MS = 450;

	/** The button number of a left press. */
	static final int LEFT = 1;

	/** The button number of a right press. */
	static final int RIGHT = 3;

	/** What one bubble is. */
	enum Kind
	{
		/** Brings another creature out. */
		SWITCH,
		/** Uses an item. */
		ITEM,
		/** Runs from the battle. */
		RUN,
		/** One creature of a cluster. */
		MEMBER,
		/** One item of the item cluster. */
		POTION
	}

	/** One bubble where it is drawn now. */
	static final class Dot
	{
		private final Kind kind;
		private final double x;
		private final double y;
		private final boolean enabled;
		private final FollowerOffer.Member member;
		private final FollowerOffer.Item item;
		private final double restX;
		private final double restY;
		private final double scale;
		private final double alpha;
		private final BubbleFlight flight;

		private Dot(Kind kind, double x, double y, boolean enabled, FollowerOffer.Member member,
			FollowerOffer.Item item)
		{
			this(kind, x, y, enabled, member, item, x, y, 1.0, 1.0, null);
		}

		private Dot(Kind kind, double x, double y, boolean enabled, FollowerOffer.Member member,
			FollowerOffer.Item item, double restX, double restY, double scale, double alpha, BubbleFlight flight)
		{
			this.kind = kind;
			this.x = x;
			this.y = y;
			this.enabled = enabled;
			this.member = member;
			this.item = item;
			this.restX = restX;
			this.restY = restY;
			this.scale = scale;
			this.alpha = alpha;
			this.flight = flight;
		}

		private Dot moved(double nx, double ny, double nscale, double nalpha, BubbleFlight nflight)
		{
			return new Dot(kind, nx, ny, enabled, member, item, restX, restY, nscale, nalpha, nflight);
		}

		/** @return the whole bubble at rest, as its shards are cut from */
		Dot landed()
		{
			return moved(restX, restY, 1.0, 1.0, null);
		}

		/** @return how far it has come on its way out or back, or null when it is out */
		BubbleFlight flight()
		{
			return flight;
		}

		/** @return where the bubble comes to rest across, which is where a press on it lands */
		double restX()
		{
			return restX;
		}

		/** @return where the bubble comes to rest down */
		double restY()
		{
			return restY;
		}

		/** @return the size as a multiple of the radius: small while it pops out, 1 once it is out */
		double scale()
		{
			return scale;
		}

		/** @return how opaque it is, from 0 to 1 */
		double alpha()
		{
			return alpha;
		}

		/** @return what it is */
		Kind kind()
		{
			return kind;
		}

		/** @return its centre across */
		double x()
		{
			return x;
		}

		/** @return its centre down */
		double y()
		{
			return y;
		}

		/** @return its radius */
		int radius()
		{
			return BubbleLayout.MAIN_RADIUS;
		}

		/** @return whether a left click does anything */
		boolean enabled()
		{
			return enabled;
		}

		/** @return the creature of a member bubble, or null */
		FollowerOffer.Member member()
		{
			return member;
		}

		/** @return the item of an item bubble, or null */
		FollowerOffer.Item item()
		{
			return item;
		}

		/**
		 * @param px a point across
		 * @param py a point down
		 * @return whether the point is on the bubble or a little outside it
		 */
		boolean contains(double px, double py)
		{
			return Math.hypot(px - x, py - y) <= radius() + BubbleHits.HIT_SLOP;
		}
	}

	/** What a press asks the plugin to do. */
	static final class Action
	{
		/** The kinds of request. */
		enum Type
		{
			/** Nothing; the press may still have changed the bubbles. */
			NONE,
			/** Bring a creature out. */
			SWITCH,
			/** Use an item on a creature. */
			ITEM,
			/** Run from the battle. */
			RUN
		}

		/** Asks for nothing. */
		static final Action NONE = new Action(Type.NONE, -1, null);

		private final Type type;
		private final int index;
		private final ItemType item;

		private Action(Type type, int index, ItemType item)
		{
			this.type = type;
			this.index = index;
			this.item = item;
		}

		/** @return what to do */
		Type type()
		{
			return type;
		}

		/** @return the creature's place, or -1 */
		int index()
		{
			return index;
		}

		/** @return the item, or null */
		ItemType item()
		{
			return item;
		}
	}

	/** Which cluster is open. */
	private enum Cluster
	{
		NONE,
		MEMBERS,
		ITEMS,
		TARGETS
	}

	private FollowerOffer offer;
	private boolean open;
	private double anchorX;
	private double anchorY;
	private Cluster cluster = Cluster.NONE;
	private ItemType picked;
	private long overSince = -1;
	private long awaySince = -1;
	private long restSince = -1;
	private Kind resting;
	private Rectangle viewport = new Rectangle();
	private MotionMode mode = MotionMode.OFF;
	private long lastNow;
	private final ShardPicker mainPicker = new ShardPicker();
	private final ShardPicker clusterPicker = new ShardPicker();
	private volatile ShardPattern pattern = ShardPattern.TRIANGLES;
	private volatile ShardPattern clusterPattern = ShardPattern.TRIANGLES;
	private volatile Tween[] pop = new Tween[0];
	private volatile List<Tween> clusterPop = Collections.emptyList();
	private String clusterKey = "";
	private volatile boolean closing;

	/** @return whether the bubbles are out */
	boolean open()
	{
		return open;
	}

	/** Puts the bubbles away at once. */
	void hide()
	{
		open = false;
		cluster = Cluster.NONE;
		picked = null;
		overSince = -1;
		awaySince = -1;
		restSince = -1;
		resting = null;
		offer = null;
		closing = false;
		pop = new Tween[0];
		clusterPop = Collections.emptyList();
		clusterKey = "";
	}

	/**
	 * Sets how the bubbles move. They start at {@link MotionMode#OFF}, where they are simply there.
	 *
	 * @param motion the "Window animations" setting
	 */
	void motion(MotionMode motion)
	{
		mode = motion == null ? MotionMode.OFF : motion;
	}

	/**
	 * Moves the model on.
	 *
	 * @param now the time
	 * @param available what may be offered, or null to put the bubbles away
	 * @param head where the follower's head is on the canvas, as x and y
	 * @param onBody whether the pointer is on or very near the follower
	 * @param pointer the pointer as x and y
	 * @param view the game's viewport
	 */
	void tick(long now, FollowerOffer available, double[] head, boolean onBody, double[] pointer, Rectangle view)
	{
		if (available == null || !available.any() || head == null)
		{
			hide();
			return;
		}

		offer = available;
		viewport = view;
		lastNow = now;
		Dot under = open && !closing ? at(pointer[0], pointer[1]) : null;
		if (!open)
		{
			anchorX = head[0];
			anchorY = head[1];
			overSince = onBody ? overSince < 0 ? now : overSince : -1;
			open = onBody && now - overSince >= OPEN_MS;
			awaySince = -1;
			if (open)
			{
				pattern = mainPicker.next();
				popOut(now, new Tween[0]);
			}

			return;
		}

		boolean wanted = under != null || onBody || nearGroup(pointer[0], pointer[1]);
		if (closing)
		{
			if (wanted)
				reopen(now);
			else if (finished(now))
				hide();

			return;
		}

		if (under == null)
		{
			anchorX = head[0];
			anchorY = head[1];
		}

		if (wanted)
		{
			awaySince = -1;
		}
		else
		{
			awaySince = awaySince < 0 ? now : awaySince;
			if (now - awaySince >= CLOSE_MS)
			{
				goBack(now);
				return;
			}
		}

		rest(now, under == null ? null : under.kind());
		syncCluster(now);
	}

	/** Sends the main bubbles out one after another, from where they are now (nothing, for a first time). */
	private void popOut(long now, Tween[] from)
	{
		Tween[] out = new Tween[3];
		for (int i = 0; i < out.length; i++)
		{
			double at = i < from.length && from[i] != null ? BubbleMotion.clamp(from[i].value(now)) : 0.0;
			out[i] = BubbleMotion.appear(at, now, i, mode).continuing(i < from.length ? from[i] : null, now);
		}

		pop = out;
		clusterKey = "";
		syncCluster(now);
	}

	/** Starts the bubbles going back to the follower; they are put away once they have arrived. */
	private void goBack(long now)
	{
		if (!mode.moves() && mode.fadeMs(BubbleMotion.RETRACT_MS) <= 0)
		{
			hide();
			return;
		}

		Tween[] shown = pop;
		Tween[] back = new Tween[shown.length];
		for (int i = 0; i < back.length; i++)
			back[i] = BubbleMotion.retract(BubbleMotion.clamp(shown[i].value(now)), now, i, mode)
				.continuing(shown[i], now);

		List<Tween> clusterBack = new ArrayList<>();
		List<Tween> was = clusterPop;
		for (int j = 0; j < was.size(); j++)
			clusterBack.add(BubbleMotion.clusterRetract(BubbleMotion.clamp(was.get(j).value(now)), now, j, mode)
				.continuing(was.get(j), now));

		pop = back;
		clusterPop = clusterBack;
		closing = true;
		resting = null;
	}

	/** The pointer came back while the bubbles were going back, so they come out again from where they are. */
	private void reopen(long now)
	{
		closing = false;
		awaySince = -1;
		popOut(now, pop);
	}

	private boolean finished(long now)
	{
		for (Tween one : pop)
		{
			if (!one.done(now))
				return false;
		}

		return true;
	}

	/** Pops the cluster's bubbles out in turn when it opens or changes, and sends them back when it closes. */
	private void syncCluster(long now)
	{
		if (offer == null)
			return;

		String key = cluster + ":" + picked + ":" + clusterSize();
		if (key.equals(clusterKey))
			return;

		clusterKey = key;
		List<Tween> out = new ArrayList<>();
		for (int j = 0; j < clusterSize(); j++)
			out.add(BubbleMotion.clusterAppear(0, now, j, mode));

		if (!out.isEmpty())
			clusterPattern = clusterPicker.next();

		clusterPop = out;
	}

	private int clusterSize()
	{
		switch (cluster)
		{
			case MEMBERS:
				return offer.others().size();
			case ITEMS:
				return offer.items().size();
			case TARGETS:
				FollowerOffer.Item item = pickedItem();
				return item == null ? 0 : item.targets().size();
			default:
				return 0;
		}
	}

	/** Opens a cluster once the pointer has rested on its bubble, and closes it when another main bubble is met. */
	private void rest(long now, Kind kind)
	{
		if (kind != resting)
		{
			resting = kind;
			restSince = now;
			if (kind == Kind.RUN || kind == Kind.SWITCH && cluster == Cluster.ITEMS
				|| kind == Kind.ITEM && cluster == Cluster.MEMBERS)
				cluster = Cluster.NONE;

			return;
		}

		if (now - restSince < CLUSTER_MS)
			return;

		if (kind == Kind.SWITCH && offer.switchEnabled())
			cluster = Cluster.MEMBERS;

		if (kind == Kind.ITEM && offer.live() && !offer.items().isEmpty() && cluster != Cluster.TARGETS)
			cluster = Cluster.ITEMS;
	}

	/**
	 * Gives every bubble where it is drawn now, the cluster's last so they are painted over the others.
	 *
	 * @return the bubbles; none while they are away
	 */
	List<Dot> dots()
	{
		if (!open || offer == null)
			return Collections.emptyList();

		List<Dot> dots = mains();
		dots.addAll(clusterDots());
		return shiftIntoView(dots);
	}

	private List<Dot> mains()
	{
		List<Kind> kinds = new ArrayList<>();
		if (offer.switchShown())
			kinds.add(Kind.SWITCH);

		if (offer.itemShown())
			kinds.add(Kind.ITEM);

		if (offer.runShown())
			kinds.add(Kind.RUN);

		List<Dot> dots = new ArrayList<>();
		double drop = BubbleLayout.ARC_RADIUS * (1 - Math.cos(Math.toRadians(BubbleLayout.ARC_STEP_DEG)));
		double top = anchorY - BubbleLayout.TAG_CLEARANCE - BubbleLayout.MAIN_RADIUS - drop;
		for (int i = 0; i < kinds.size(); i++)
		{
			double angle = Math.toRadians((i - (kinds.size() - 1) / 2.0) * BubbleLayout.ARC_STEP_DEG);
			double x = anchorX + BubbleLayout.ARC_RADIUS * Math.sin(angle);
			double y = top + BubbleLayout.ARC_RADIUS * (1 - Math.cos(angle));
			dots.add(new Dot(kinds.get(i), x, y, enabled(kinds.get(i)), null, null));
		}

		return dots;
	}

	private boolean enabled(Kind kind)
	{
		if (kind == Kind.SWITCH)
			return offer.switchEnabled();

		return kind == Kind.ITEM ? offer.itemEnabled() : offer.runEnabled();
	}

	/**
	 * Lays the open cluster out as a honeycomb round its main bubble, as the jars are round the Catch bubble: the
	 * nearest slot first, then outward, skipping a slot that is off the screen or on a main bubble. The creatures go to
	 * the left of Switch, which has nothing beside it on that side; the potions and their targets go above Item, which
	 * has Switch on its left.
	 */
	private List<Dot> clusterDots()
	{
		List<Dot> dots = new ArrayList<>();
		List<Kind> kinds = new ArrayList<>();
		List<Boolean> enabled = new ArrayList<>();
		List<FollowerOffer.Member> members = new ArrayList<>();
		List<FollowerOffer.Item> items = new ArrayList<>();
		if (cluster == Cluster.MEMBERS)
		{
			for (FollowerOffer.Member member : offer.others())
				addEntry(kinds, enabled, members, items, Kind.MEMBER, offer.switchEnabled(), member, null);
		}
		else if (cluster == Cluster.ITEMS)
		{
			for (FollowerOffer.Item item : offer.items())
			{
				addEntry(kinds, enabled, members, items, Kind.POTION, offer.live() && !item.targets().isEmpty(), null,
					item);
			}
		}
		else if (cluster == Cluster.TARGETS)
		{
			FollowerOffer.Item item = pickedItem();
			if (item == null)
				return dots;

			for (FollowerOffer.Member member : item.targets())
				addEntry(kinds, enabled, members, items, Kind.MEMBER, offer.live(), member, item);
		}

		if (kinds.isEmpty())
			return dots;

		List<Dot> mains = mains();
		List<Point2D.Double> centres = new ArrayList<>();
		Point2D.Double owner = null;
		for (Dot main : mains)
		{
			centres.add(new Point2D.Double(main.x, main.y));
			if (main.kind == (cluster == Cluster.MEMBERS ? Kind.SWITCH : Kind.ITEM))
				owner = centres.get(centres.size() - 1);
		}

		if (owner == null)
			owner = new Point2D.Double(anchorX, anchorY);

		Rectangle area = viewport.width > 0 ? viewport : new Rectangle(-100000, -100000, 200000, 200000);
		boolean above = cluster != Cluster.MEMBERS;
		BubbleLayout.ClusterPlan plan = BubbleLayout.cluster(owner.x, owner.y, kinds.size(), centres,
			BubbleLayout.MAIN_RADIUS * BubbleLayout.GROUP_GROWTH, area, Collections.emptyList(), above);
		for (int i = 0; i < kinds.size() && i < plan.slots().size(); i++)
		{
			Point2D.Double slot = plan.slots().get(i);
			dots.add(new Dot(kinds.get(i), slot.x, slot.y, enabled.get(i), members.get(i), items.get(i)));
		}

		return dots;
	}

	private static void addEntry(List<Kind> kinds, List<Boolean> enabled, List<FollowerOffer.Member> members,
		List<FollowerOffer.Item> items, Kind kind, boolean on, FollowerOffer.Member member, FollowerOffer.Item item)
	{
		kinds.add(kind);
		enabled.add(on);
		members.add(member);
		items.add(item);
	}

	/** Moves the whole group so that none of it hangs outside the viewport. */
	private List<Dot> shiftIntoView(List<Dot> dots)
	{
		if (dots.isEmpty() || viewport.width <= 0)
			return dots;

		double reach = BubbleLayout.MAIN_RADIUS + BubbleLayout.EDGE_INSET;
		double left = dots.stream()
				.mapToDouble(Dot::x)
				.min()
				.getAsDouble() - reach;
		double right = dots.stream()
				.mapToDouble(Dot::x)
				.max()
				.getAsDouble() + reach;
		double top = dots.stream()
				.mapToDouble(Dot::y)
				.min()
				.getAsDouble() - reach;
		double dx = Math.max(0, viewport.x - left) - Math.max(0, right - viewport.x - viewport.width);
		double dy = Math.max(0, viewport.y - top);
		if (dx == 0 && dy == 0)
			return dots;

		List<Dot> moved = new ArrayList<>();
		for (Dot dot : dots)
			moved.add(new Dot(dot.kind, dot.x + dx, dot.y + dy, dot.enabled, dot.member, dot.item));

		return moved;
	}

	/** @return whether a point is within the rectangle round all the bubbles, so crossing the gaps keeps them out */
	private boolean nearGroup(double px, double py)
	{
		List<Dot> dots = dots();
		double reach = BubbleLayout.MAIN_RADIUS * 2.0;
		return !dots.isEmpty()
			&& px >= dots.stream().mapToDouble(Dot::x).min().getAsDouble() - reach
			&& px <= dots.stream().mapToDouble(Dot::x).max().getAsDouble() + reach
			&& py >= dots.stream().mapToDouble(Dot::y).min().getAsDouble() - reach
			&& py <= dots.stream().mapToDouble(Dot::y).max().getAsDouble() + reach;
	}

	/**
	 * Gives every bubble where it is drawn at a moment: popping out along its curve and growing, or going back, and
	 * still where it rests once it is out. Each has {@link Dot#restX()} and {@link Dot#restY()} to tell which is which.
	 *
	 * @param now the time
	 * @return the bubbles, the cluster's last; none while they are away
	 */
	List<Dot> frames(long now)
	{
		if (!open || offer == null)
			return Collections.emptyList();

		List<Dot> rest = dots();
		int mains = mains().size();
		Tween[] out = pop;
		List<Tween> cluster = clusterPop;
		Point2D.Double home = new Point2D.Double(anchorX, anchorY);
		List<Dot> drawn = new ArrayList<>();
		for (int i = 0; i < rest.size(); i++)
		{
			Dot dot = rest.get(i);
			boolean main = i < mains;
			int slot = main ? i : i - mains;
			double t = progressOf(main ? out : null, cluster, slot, now);
			Point2D origin = main ? home : originOfCluster(rest, mains, home);
			double bend = main ? BubbleMotion.bend(slot, dot.radius()) : -1.4 * dot.radius();
			Point2D.Double resting = new Point2D.Double(dot.x, dot.y);
			Point2D.Double at = BubbleMotion.position(origin, resting, bend, t, mode);
			Tween tween = tweenOf(main ? out : null, cluster, slot);
			BubbleFlight flight = tween == null ? null
				: BubbleFlight.of(origin, resting, bend, tween, now, mode, main ? pattern : clusterPattern);
			drawn.add(dot.moved(at.x, at.y, BubbleMotion.scale(t, mode), BubbleMotion.alpha(t, mode), flight));
		}

		return drawn;
	}

	private Point2D originOfCluster(List<Dot> rest, int mains, Point2D home)
	{
		Kind owner = cluster == Cluster.MEMBERS ? Kind.SWITCH : Kind.ITEM;
		for (int i = 0; i < mains && i < rest.size(); i++)
		{
			if (rest.get(i).kind == owner)
				return new Point2D.Double(rest.get(i).x, rest.get(i).y);
		}

		return home;
	}

	private static double progressOf(Tween[] mains, List<Tween> cluster, int slot, long now)
	{
		Tween tween = tweenOf(mains, cluster, slot);
		return tween == null ? 1.0 : tween.value(now);
	}

	private static Tween tweenOf(Tween[] mains, List<Tween> cluster, int slot)
	{
		if (mains != null)
			return slot < mains.length ? mains[slot] : null;

		return slot < cluster.size() ? cluster.get(slot) : null;
	}

	/**
	 * Gives the bubbles a press or the pointer can reach: the ones that have come far enough out, and none while they
	 * are going back.
	 *
	 * @return the bubbles where they rest
	 */
	List<Dot> reachable()
	{
		if (closing || !open || offer == null)
			return Collections.emptyList();

		List<Dot> rest = dots();
		int mains = mains().size();
		Tween[] out = pop;
		List<Tween> cluster = clusterPop;
		List<Dot> reach = new ArrayList<>();
		for (int i = 0; i < rest.size(); i++)
		{
			boolean main = i < mains;
			double t = progressOf(main ? out : null, cluster, main ? i : i - mains, lastNow);
			if (t >= WildBubbles.CLICKABLE_AT)
				reach.add(rest.get(i));
		}

		return reach;
	}

	/**
	 * Finds the bubble under a point.
	 *
	 * @param x across
	 * @param y down
	 * @return the topmost bubble there, or null
	 */
	Dot at(double x, double y)
	{
		List<Dot> dots = reachable();
		for (int i = dots.size() - 1; i >= 0; i--)
		{
			if (dots.get(i).contains(x, y))
				return dots.get(i);
		}

		return null;
	}

	/**
	 * Acts on a press.
	 *
	 * @param x across
	 * @param y down
	 * @param button {@link #LEFT} or {@link #RIGHT}
	 * @return what the plugin is to do
	 */
	Action press(double x, double y, int button)
	{
		Action action = pressed(x, y, button);
		syncCluster(lastNow);
		return action;
	}

	private Action pressed(double x, double y, int button)
	{
		Dot dot = at(x, y);
		if (dot == null)
			return Action.NONE;

		switch (dot.kind())
		{
			case SWITCH:
				return pressSwitch();
			case ITEM:
				return pressItem();
			case RUN:
				return button == LEFT && dot.enabled() ? new Action(Action.Type.RUN, -1, null) : Action.NONE;
			case POTION:
				return button == LEFT && dot.enabled() ? pick(dot.item()) : Action.NONE;
			default:
				return button == LEFT && dot.enabled() ? chose(dot) : Action.NONE;
		}
	}

	/** Either click opens the list, and the creature to bring out is picked there. */
	private Action pressSwitch()
	{
		if (offer.switchEnabled())
			cluster = Cluster.MEMBERS;

		return Action.NONE;
	}

	/** Either click opens the bag, and the item to use is picked there. */
	private Action pressItem()
	{
		if (offer.itemEnabled())
			cluster = Cluster.ITEMS;

		return Action.NONE;
	}

	/** An item picked from the list is used at once on the one creature it helps, or asks which of several. */
	private Action pick(FollowerOffer.Item item)
	{
		if (item.targets().size() == 1)
		{
			cluster = Cluster.NONE;
			return new Action(Action.Type.ITEM, item.targets().get(0).index(), item.type());
		}

		picked = item.type();
		cluster = Cluster.TARGETS;
		return Action.NONE;
	}

	private Action chose(Dot dot)
	{
		cluster = Cluster.NONE;
		if (dot.item() == null)
			return new Action(Action.Type.SWITCH, dot.member().index(), null);

		return new Action(Action.Type.ITEM, dot.member().index(), dot.item().type());
	}

	private FollowerOffer.Item pickedItem()
	{
		return offer.items()
				.stream()
				.filter(item -> item.type() == picked)
				.findFirst()
				.orElse(null);
	}

	/**
	 * Says what a bubble would do, for its tooltip.
	 *
	 * @param dot the bubble
	 * @return the words
	 */
	String tip(Dot dot)
	{
		boolean waiting = offer != null && !offer.live();
		switch (dot.kind())
		{
			case SWITCH:
				if (waiting)
					return "Switch: wait for your turn";

				if (!dot.enabled())
					return "No other creature to switch to";

				return offer.inBattle() ? "Choose who to switch to" : "Switch lead";

			case ITEM:
				if (waiting)
					return "Item: wait for your turn";

				return dot.enabled() ? "Open your items" : "You have no items";

			case RUN:
				return runTip();

			case POTION:
				return dot.item().type().label() + " x" + dot.item().count()
					+ (dot.item().targets().isEmpty() ? ": would do nothing" : "");

			default:
				FollowerOffer.Member member = dot.member();
				return member.name() + " LV " + member.level() + ", " + Math.round(member.health() * 100)
					+ "% health";
		}
	}

	private String runTip()
	{
		if (!offer.live())
			return "Run: wait for your turn";

		return offer.runChance() >= 1.0 ? "Run away"
			: "Run: " + Math.round(offer.runChance() * 100) + "% chance to get away";
	}
}
