/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.WorldEntity;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws the thrown jar flying in an arc from the player to the creature's feet, on the player's own screen only, then
 * standing there while the catch plays out ({@link JarLanding}): it rocks as the intro's jar does; on a catch a
 * burst themed to the jar ({@link JarBurst}) pops out of it before it fades, and when the creature breaks free the jar
 * cracks and shatters ({@link JarShatter}). The jar is a 3D model ({@link JarShapes})
 * that spins and tumbles end over end in the air and lands upright with its front to the camera; if it cannot be
 * drawn, its flat picture flies and stands instead. The flight starts where the player stood at the release and
 * follows the creature until it lands; the jar then stays where it landed. Everything is measured in the top-level
 * world view, so a throw from a boat aims true. Every client call is guarded, so a failure here can never break the
 * drawing of the rest of the screen.
 */
final class JarFlightOverlay extends Overlay
{
	/**
	 * How big the flat jar picture is drawn when the jar model cannot be, in pixels: smaller than the jar icon
	 * elsewhere, to match the size of the thrown jar's model.
	 */
	static final int FLAT_SIZE = 10;

	private static final Logger log = LoggerFactory.getLogger(JarFlightOverlay.class);

	/** The height of the player's hand above the ground, in local units. */
	private static final int HAND_HEIGHT = 100;

	/** Client ticks the jar takes to turn once. */
	private static final double TURN_TICKS = 20;

	/** The alpha of the ring round a jar in flight, a little fainter than on a still picture. */
	private static final int EDGE_ALPHA = 0xB4;

	/** The widest or tallest picture drawn for the model, in pixels; a camera right on the jar shows the flat one. */
	private static final int LARGEST = 400;

	/** How high a standing jar's mouth is, as a share of its height: where the shards of a creature go in. */
	static final double MOUTH = 0.85;

	/** What {@link #standingModel} gives for a jar behind the camera: nothing is drawn, not even the flat picture. */
	private static final double[] BEHIND = new double[0];

	/** One end of a flight: a place on the top-level ground and an absolute height, larger being higher. */
	private static final class End
	{
		private final LocalPoint point;
		private final double height;

		private End(LocalPoint point, double height)
		{
			this.point = point;
			this.height = height;
		}
	}

	private final Client client;
	private final Map<JarType, JarModel> models = new EnumMap<>(JarType.class);
	private final Map<JarType, JarModel> opened = new EnumMap<>(JarType.class);
	private boolean flat;
	private JarType jar;
	private CatchOutcome outcome = CatchOutcome.CAUGHT;
	private boolean gilded;
	private long seed;
	private Supplier<StageAnchors.Spot> target;
	private Supplier<ShardStream> shards;
	private End release;
	private End landed;
	private End[] trail = new End[0];
	private int age;
	private int flightTicks = JarFlight.MIN_FLIGHT;
	private int arc = JarFlight.MIN_ARC;

	/**
	 * Creates the overlay with no jar in the air.
	 *
	 * @param client the game client
	 */
	JarFlightOverlay(Client client)
	{
		this.client = client;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/**
	 * Starts a flight to a creature's feet.
	 *
	 * @param thrown the jar that was thrown
	 * @param result what the throw leads to, which says how the jar acts once it lands
	 * @param gold whether the creature is gilded, which adds gold to the burst of a catch
	 * @param place finds where the creature's body is drawn each time it is asked, or null for nothing to draw
	 * @return client ticks this throw lands later than a short one, for everything timed from the landing
	 */
	int start(JarType thrown, CatchOutcome result, boolean gold, Supplier<StageAnchors.Spot> place)
	{
		return start(thrown, result, gold, place, null);
	}

	/**
	 * Starts a flight to a creature's feet, in a Tessellation look: the creature's shards stream into the jar once it
	 * has landed ({@link ShardStream}).
	 *
	 * @param thrown the jar that was thrown
	 * @param result what the throw leads to, which says how the jar acts once it lands
	 * @param gold whether the creature is gilded, which adds gold to the burst of a catch
	 * @param place finds where the creature's body is drawn each time it is asked, or null for nothing to draw
	 * @param stream finds the creature's shards each time it is asked, null until it has broken into them; or null
	 *     for no stream
	 * @return client ticks this throw lands later than a short one, for everything timed from the landing
	 */
	int start(JarType thrown, CatchOutcome result, boolean gold, Supplier<StageAnchors.Spot> place,
		Supplier<ShardStream> stream)
	{
		shards = stream;
		jar = place == null ? null : thrown;
		outcome = result;
		gilded = gold;
		seed = ThreadLocalRandom.current().nextLong();
		target = place;
		release = null;
		landed = null;
		trail = new End[result == CatchOutcome.FLED ? JarLanding.ticks(result) + 1 : 0];
		flat = false;
		age = 0;
		double tiles = jar == null ? 0 : tilesTo(place);
		flightTicks = JarFlight.flightTicks(tiles);
		arc = JarFlight.arc(tiles);
		return JarFlight.delay(tiles);
	}

	/** Moves the throw on by one client tick, and ends it once the jar on the ground is gone. */
	void clientTick()
	{
		if (jar == null)
			return;

		age++;
		if (age >= landing() + JarLanding.ticks(outcome))
		{
			clear();
			return;
		}

		if (age == JarFlight.RELEASE_TICK)
			release = hand();

		if (age == landing())
			landed = feet();

		int since = age - landing();
		if (since >= 0 && since < trail.length)
			trail[since] = feet();
	}

	/** @return the client tick at which this throw lands */
	private int landing()
	{
		return JarFlight.RELEASE_TICK + flightTicks;
	}

	/** Ends any flight at once, for a logout, a world hop or the plugin stopping. */
	void clear()
	{
		jar = null;
		target = null;
		shards = null;
		release = null;
		landed = null;
		trail = new End[0];
		age = 0;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		JarType flying = jar;
		if (flying == null || age < JarFlight.RELEASE_TICK)
			return null;

		try
		{
			if (JarFlight.flying(age, flightTicks))
				draw(graphics, flying);
			else
				drawStanding(graphics, flying);
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: could not draw the jar in flight", e);
			clear();
		}

		return null;
	}

	/**
	 * Draws the jar at its place for the current moment of the flight.
	 *
	 * @param graphics the canvas
	 * @param flying the jar being thrown
	 */
	private void draw(Graphics2D graphics, JarType flying)
	{
		Supplier<StageAnchors.Spot> place = target;
		StageAnchors.Spot body = place == null ? null : place.get();
		End from = release;
		if (body == null || body.point() == null || from == null)
			return;

		WorldView world = client.getTopLevelWorldView();
		LocalPoint to = body.point();
		double progress = JarFlight.progress(age, flightTicks);
		LocalPoint at = new LocalPoint(
			(int) Math.round(JarFlight.between(from.point.getX(), to.getX(), progress)),
			(int) Math.round(JarFlight.between(from.point.getY(), to.getY(), progress)),
			world);
		double end = ground(to) + JarLiveView.PIVOT_HEIGHT;
		double height = JarFlight.height(from.height, end, progress, arc);
		if (!flat && drawFlying(graphics, flying, at, height, from.point, to))
			return;

		BufferedImage image = JarIcons.source(flying, JarIcons.pixels(graphics, FLAT_SIZE));
		int plane = world.getPlane();
		Point screen = Perspective.localToCanvas(client, at, plane, (int) Math.round(height - ground(at)));
		if (image == null || screen == null)
			return;

		double half = FLAT_SIZE / 2.0;
		CrispImages.draw(graphics, image, screen.getX() - half, screen.getY() - half, FLAT_SIZE);
	}

	/**
	 * Draws the 3D jar in the air. It turns end over end a whole number of times and about its axis to face the
	 * camera, so it lands upright with its front to the player, the way it then stands.
	 *
	 * @param graphics the canvas
	 * @param flying the jar being thrown
	 * @param at where the jar is over the ground
	 * @param height its height, larger being higher
	 * @param from where it was thrown from
	 * @param to where it is going
	 * @return whether nothing else is to be drawn
	 */
	private boolean drawFlying(Graphics2D graphics, JarType flying, LocalPoint at, double height, LocalPoint from,
		LocalPoint to)
	{
		try
		{
			JarLiveView.Camera camera = camera(client);
			double progress = JarFlight.progress(age, flightTicks);
			double tumble = JarFlight.tumble(progress, flightTicks, TURN_TICKS);
			double spin = tumble + JarLiveView.facing(camera) * progress;
			JarLiveView view = JarLiveView.flying(camera, new double[] {at.getX(), at.getY(), -height}, spin, tumble,
				to.getX() - from.getX(), to.getY() - from.getY());
			return drawModel(graphics, flying, view, 0.5 + 0.5 * Math.sin(tumble * 2), false);
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: could not draw the 3D jar", e);
			flat = true;
			return false;
		}
	}

	/**
	 * Draws the jar standing where it landed: rocking, then on a catch bursting and fading, when the creature breaks
	 * free cracking and shattering, and when it runs popping its cork, tipping over, rolling and fading, while the
	 * creature dashes off kicking up dust.
	 *
	 * @param graphics the canvas
	 * @param standing the jar that was thrown
	 */
	private void drawStanding(Graphics2D graphics, JarType standing)
	{
		End spot = landed;
		if (spot == null)
			return;

		int since = age - landing();
		double lean = JarLanding.tilt(outcome, since, seed);
		double roll = JarLanding.roll(outcome, since, seed);
		boolean shown = JarLanding.opacity(outcome, since) > 0;
		drawShards(graphics, spot, since);
		Graphics2D faded = (Graphics2D) graphics.create();
		try
		{
			faded.setComposite(AlphaComposite.SrcOver.derive((float) JarLanding.opacity(outcome, since)));
			double[] ends = flat ? null : standingModel(faded, standing, spot, new double[] {lean, roll}, since, shown);
			if (ends == null)
				ends = standingPicture(faded, standing, spot, lean, shown);

			if (ends != null && ends.length == 4)
				drawEffects(graphics, standing, since, ends);

			if (outcome == CatchOutcome.FLED)
				drawFlee(graphics, standing, spot, since);
		}
		finally
		{
			faded.dispose();
		}
	}

	/**
	 * Gives the middle of the mouth of a jar on the ground.
	 *
	 * @param x where the jar stands
	 * @param y the same, northward
	 * @param ground the height of the ground there as the game counts it, larger being lower
	 * @return the mouth's x, y and height, counted the same way
	 */
	static double[] mouth(double x, double y, double ground)
	{
		return new double[] {x, y, ground - MOUTH * JarLiveView.JAR_HEIGHT};
	}

	/**
	 * Draws the creature's shards streaming into the jar's mouth, in a Tessellation look, behind the jar so they go
	 * into it. A failure ends the stream for this throw.
	 *
	 * @param graphics the canvas
	 * @param spot the middle of the jar's base where it landed
	 * @param since client ticks since the landing
	 */
	private void drawShards(Graphics2D graphics, End spot, int since)
	{
		Supplier<ShardStream> source = shards;
		double progress = TargetScript.stream(outcome, TargetScript.LAND + since);
		ShardStream stream = source == null || progress < 0 ? null : source.get();
		if (stream == null)
			return;

		try
		{
			double[] mouth = mouth(spot.point.getX(), spot.point.getY(), -spot.height);
			ShardStreamPainter.paint(graphics, stream.at(progress, mouth), camera(client));
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: could not draw the shards going into the jar", e);
			shards = null;
		}
	}

	/**
	 * Draws what plays on and about the standing jar at this moment: cracks, shards or the burst.
	 *
	 * @param graphics the canvas
	 * @param standing the jar that was thrown
	 * @param since client ticks since the landing
	 * @param ends the middle of the jar's base and the top of its cork on the canvas, as x, y, x, y
	 */
	private void drawEffects(Graphics2D graphics, JarType standing, int since, double[] ends)
	{
		JarShatterPainter.Fit fit = new JarShatterPainter.Fit(new double[] {ends[0], ends[1]},
			new double[] {ends[2], ends[3]});
		double crack = JarLanding.crack(outcome, since, seed);
		if (crack >= 0)
			JarShatterPainter.cracks(graphics, JarShatter.cracks(crack, seed), fit, 1.0);

		double shatter = JarLanding.shatter(outcome, since);
		if (shatter >= 0)
			JarShatterPainter.pieces(graphics, JarShatter.pieces(standing, shatter, seed), fit);

		double burst = JarLanding.burst(outcome, since);
		if (burst >= 0)
			JarBurstPainter.paint(graphics, JarBurst.at(standing, gilded, burst, seed), ends[2], ends[3],
				fit.pixels(), 1.0);
	}

	/**
	 * Places the standing 3D jar and draws it: upright and leaning, or once a creature has got out, opened, tipped
	 * over and rolling. A failure is remembered, so the rest of this throw shows the flat picture.
	 *
	 * @param graphics the canvas
	 * @param standing the jar that was thrown
	 * @param spot the middle of its base on the ground
	 * @param turns how far it leans, positive to the camera's right, and how far it has rolled on its side, in radians
	 * @param since client ticks since the landing
	 * @param shown whether the jar itself is drawn, or only placed for what plays about it
	 * @return the middle of its base and the top of its cork on the canvas as x, y, x, y, {@link #BEHIND} when it is
	 *     behind the camera, or null when the flat picture is to be drawn
	 */
	private double[] standingModel(Graphics2D graphics, JarType standing, End spot, double[] turns, int since,
		boolean shown)
	{
		try
		{
			double[] stood = {spot.point.getX(), spot.point.getY(), -spot.height};
			boolean empty = JarLanding.opened(outcome, since);
			JarLiveView view = empty
				? JarLiveView.toppled(camera(client), stood, turns[0], turns[1])
				: JarLiveView.standing(camera(client), stood, turns[0]);
			if (!view.inFront())
				return BEHIND;

			if (shown && !drawModel(graphics, standing, view, 0.5, empty))
				return null;

			double[] top = view.screen(view.view(new double[] {0, JarShapes.HEIGHT - JarLathe.PIVOT, 0}));
			double[] base = view.screen(view.view(new double[] {0, -JarLathe.PIVOT, 0}));
			return new double[] {base[0], base[1], top[0], top[1]};
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: could not draw the standing 3D jar", e);
			flat = true;
			return null;
		}
	}

	/**
	 * Draws what plays as a creature gets out of the jar and runs: the cork popping off, a "!" over the creature's
	 * head, the dust it kicks up and speed lines behind it.
	 *
	 * @param graphics the canvas
	 * @param standing the jar that was thrown
	 * @param spot the middle of the jar's base where it landed
	 * @param since client ticks since the landing
	 */
	private void drawFlee(Graphics2D graphics, JarType standing, End spot, int since)
	{
		JarShatterPainter.Fit fit = uprightFit(spot);
		if (fit == null)
			return;

		double pop = JarLanding.pop(outcome, since);
		if (pop >= 0)
			JarShatterPainter.pieces(graphics, JarShatter.popped(standing, pop, seed), fit);

		double[][] feet = new double[trail.length][];
		for (int i = 0; i < trail.length && i <= since; i++)
			feet[i] = canvas(trail[i], 0);

		JarFleePainter.dust(graphics, JarFlee.dust(outcome, since, seed), feet, fit.pixels());
		Supplier<StageAnchors.Spot> place = target;
		StageAnchors.Spot body = place == null ? null : place.get();
		if (body == null || body.point() == null)
			return;

		End now = new End(body.point(), ground(body.point()));
		double[] at = canvas(now, 0);
		double[] head = canvas(now, body.height());
		double[] exclaim = JarFlee.exclaim(outcome, since);
		if (exclaim != null && head != null)
			JarFleePainter.exclaim(graphics, head, exclaim, fit.pixels());

		double strength = JarFlee.streaks(outcome, since);
		double[] before = since >= 3 && since - 3 < feet.length ? feet[since - 3] : null;
		if (strength <= 0 || at == null || head == null || before == null)
			return;

		double dx = at[0] - before[0];
		double dy = at[1] - before[1];
		double length = Math.hypot(dx, dy);
		if (length > 0.5)
			JarFleePainter.streaks(graphics, at, new double[] {dx / length, dy / length}, at[1] - head[1], strength);
	}

	/**
	 * Fits the jar to the canvas as it stood upright where it landed, for what flies off it whichever way it has
	 * fallen since.
	 *
	 * @param spot the middle of its base on the ground
	 * @return the fit, or null when the jar cannot be placed
	 */
	private JarShatterPainter.Fit uprightFit(End spot)
	{
		if (!flat)
		{
			JarLiveView view = JarLiveView.standing(camera(client),
				new double[] {spot.point.getX(), spot.point.getY(), -spot.height}, 0);
			if (!view.inFront())
				return null;

			double[] top = view.screen(view.view(new double[] {0, JarShapes.HEIGHT - JarLathe.PIVOT, 0}));
			double[] base = view.screen(view.view(new double[] {0, -JarLathe.PIVOT, 0}));
			return new JarShatterPainter.Fit(base, top);
		}

		double[] base = canvas(spot, 0);
		return base == null ? null : new JarShatterPainter.Fit(base, new double[] {base[0], base[1] - FLAT_SIZE});
	}

	/**
	 * Places a point over the ground on the canvas.
	 *
	 * @param end the place, or null
	 * @param above how far above the ground, in local units
	 * @return x and y on the canvas, or null when it cannot be placed
	 */
	private double[] canvas(End end, int above)
	{
		if (end == null)
			return null;

		Point point = Perspective.localToCanvas(client, end.point, client.getTopLevelWorldView().getPlane(), above);
		return point == null ? null : new double[] {point.getX(), point.getY()};
	}

	/**
	 * Places the jar's flat picture standing on the ground and draws it, leaning about the middle of its base.
	 *
	 * @param graphics the canvas
	 * @param standing the jar that was thrown
	 * @param spot the middle of its base on the ground
	 * @param lean how far it leans, positive to the right
	 * @param shown whether the picture itself is drawn, or only placed for what plays about it
	 * @return the middle of its base and the top of the picture on the canvas as x, y, x, y, or null when it cannot be
	 *     placed
	 */
	private double[] standingPicture(Graphics2D graphics, JarType standing, End spot, double lean, boolean shown)
	{
		BufferedImage image = JarIcons.source(standing, JarIcons.pixels(graphics, FLAT_SIZE));
		Point base = Perspective.localToCanvas(client, spot.point, client.getTopLevelWorldView().getPlane(), 0);
		if (image == null || base == null)
			return null;

		double size = FLAT_SIZE;
		if (shown)
		{
			Graphics2D leaning = (Graphics2D) graphics.create();
			try
			{
				leaning.rotate(lean, base.getX(), base.getY());
				CrispImages.draw(leaning, image, base.getX() - size / 2, base.getY() - size, FLAT_SIZE);
			}
			finally
			{
				leaning.dispose();
			}
		}

		return new double[] {base.getX(), base.getY(), base.getX() + Math.sin(lean) * size,
			base.getY() - Math.cos(lean) * size};
	}

	/**
	 * Draws the 3D jar as a view sees it.
	 *
	 * @param graphics the canvas
	 * @param type the jar
	 * @param view the camera's view of it
	 * @param flicker from 0 to 1, how bright its glow is at this moment
	 * @param empty whether the jar is drawn opened, with no cork and nothing in it
	 * @return whether nothing else is to be drawn: true also when the jar is behind the camera
	 */
	private boolean drawModel(Graphics2D graphics, JarType type, JarLiveView view, double flicker, boolean empty)
	{
		JarModel model = empty
			? opened.computeIfAbsent(type, JarShapes::opened)
			: models.computeIfAbsent(type, kind -> JarShapes.build(kind, true));
		if (!view.inFront())
			return true;

		Rectangle area = JarRenderer.bounds(model, view);
		if (area.width > LARGEST || area.height > LARGEST)
			return false;

		int samples = Math.max(area.width, area.height) <= 64 ? 4 : 2;
		graphics.drawImage(JarRenderer.render(model, view, area, samples, flicker, EDGE_ALPHA), area.x, area.y, null);
		return true;
	}

	/**
	 * Reads the game's camera the way the game itself projects with it: the GPU plugin draws with a finer camera than
	 * the plain renderer does.
	 *
	 * @param client the game client
	 * @return the camera as it is now
	 */
	static JarLiveView.Camera camera(Client client)
	{
		if (client.isGpu())
		{
			double[] position = {client.getCameraFpX(), client.getCameraFpY(), client.getCameraFpZ()};
			return new JarLiveView.Camera(position, client.getCameraFpYaw(), client.getCameraFpPitch(),
				client.getScale(), client.getViewportXOffset() + client.getViewportWidth() / 2.0,
				client.getViewportYOffset() + client.getViewportHeight() / 2.0);
		}

		double[] position = {client.getCameraX(), client.getCameraY(), client.getCameraZ()};
		return new JarLiveView.Camera(position, JarLiveView.radians(client.getCameraYaw()),
			JarLiveView.radians(client.getCameraPitch()), client.getScale(),
			client.getViewportXOffset() + client.getViewportWidth() / 2,
			client.getViewportYOffset() + client.getViewportHeight() / 2);
	}

	/**
	 * Measures a throw.
	 *
	 * @param place finds the creature's body
	 * @return the distance from the player to it in tiles, or 0 when either end is unknown
	 */
	private double tilesTo(Supplier<StageAnchors.Spot> place)
	{
		LocalPoint from = player();
		StageAnchors.Spot body = place.get();
		if (from == null || body == null || body.point() == null)
			return 0;

		return Math.hypot(body.point().getX() - from.getX(), body.point().getY() - from.getY())
			/ Perspective.LOCAL_TILE_SIZE;
	}

	/** @return the creature's feet now, where the jar lands, or null when the creature cannot be placed */
	private End feet()
	{
		Supplier<StageAnchors.Spot> place = target;
		StageAnchors.Spot body = place == null ? null : place.get();
		if (body == null || body.point() == null)
			return null;

		return new End(body.point(), ground(body.point()));
	}

	/** @return where the jar leaves the hand now, or null when the player cannot be placed */
	private End hand()
	{
		LocalPoint from = player();
		return from == null ? null : new End(from, ground(from) + HAND_HEIGHT);
	}

	/**
	 * Places the player in the top-level world view, which is where creatures are placed. On a boat the player's own
	 * coordinates are the boat's, so they are carried over to the main world.
	 *
	 * @return the player's place, or null when it is unknown
	 */
	private LocalPoint player()
	{
		Player player = client.getLocalPlayer();
		if (player == null || player.getWorldView() == null)
			return null;

		LocalPoint local = player.getLocalLocation();
		WorldView view = player.getWorldView();
		if (local == null || view.isTopLevel())
			return local;

		WorldView top = client.getTopLevelWorldView();
		WorldEntity boat = top.worldEntities().byIndex(view.getId());
		return boat == null ? null : boat.transformToMainWorld(local);
	}

	/**
	 * Gives the absolute height of the ground; the game counts upwards as negative, so it is turned over here.
	 *
	 * @param point a place in the top-level world view
	 * @return the height, larger being higher
	 */
	private double ground(LocalPoint point)
	{
		return -Perspective.getTileHeight(client, point, client.getTopLevelWorldView().getPlane());
	}
}
