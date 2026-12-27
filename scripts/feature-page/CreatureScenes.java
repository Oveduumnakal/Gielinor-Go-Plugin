package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;

/**
 * Acts out what a wild creature does: coming out, being caught, breaking free and running off. The timing,
 * the shards, the pen lines, the jar and its effects all come from the plugin; only the ground and the camera are made
 * here.
 */
final class CreatureScenes
{
	private static final int EDGE_ALPHA = 0xB4;
	private static final double HAND = 100;
	private static final double SPIN_TICKS = 20;
	private static final int TURN_TICKS = 8;
	private static final int SHOWN_TICKS = 30;

	/** A creature together with the animations its scenes need. */
	static final class Actor
	{
		final SceneModel model;
		final CacheModels.Motion idle;
		final CacheModels.Motion walk;
		final CacheModels.Motion attack;
		final CacheModels.Motion defend;

		Actor(SceneModel model, CacheModels.Motion idle, CacheModels.Motion walk, CacheModels.Motion attack,
			CacheModels.Motion defend)
		{
			this.model = model;
			this.idle = idle;
			this.walk = walk;
			this.attack = attack;
			this.defend = defend;
		}
	}

	/** How a creature is being built up or taken apart. */
	private static final class Build
	{
		private final CreatureSketch sketch;
		private final CreatureThreads threads;
		private final float[] order;
		private final boolean backward;
		private final int from;
		private final int ticks;

		private Build(CreatureSketch sketch, CreatureThreads threads, float[] order, boolean backward, int from,
			int ticks)
		{
			this.sketch = sketch;
			this.threads = threads;
			this.order = order;
			this.backward = backward;
			this.from = from;
			this.ticks = ticks;
		}

		private double done(int tick)
		{
			return Math.max(0, Math.min(1, (tick - from) / (double) ticks));
		}
	}

	private final ScenePainter scene;
	private final Actor actor;
	private final CreatureLook look;
	private final double facing;

	/**
	 * @param scene the ground
	 * @param actor the creature
	 * @param look how creatures come and go
	 * @param facing which way it stands, in radians; 0 is toward the camera
	 */
	CreatureScenes(ScenePainter scene, Actor actor, CreatureLook look, double facing)
	{
		this.scene = scene;
		this.actor = actor;
		this.look = look;
		this.facing = facing;
	}

	private float[] appearing()
	{
		float[][] v = actor.model.rest;
		int[][] c = actor.model.corners;
		return look.drawn() ? ModelAssembly.order(v[0], v[1], v[2], c[0], c[1], c[2], actor.model.faces())
			: ModelAssembly.varied(v[0], v[1], v[2], c[0], c[1], c[2], actor.model.faces(), 5);
	}

	private float[] outward()
	{
		float[][] v = actor.model.rest;
		int[][] c = actor.model.corners;
		return ModelAssembly.outward(v[0], v[1], v[2], c[0], c[1], c[2], actor.model.faces());
	}

	private float[] upward()
	{
		float[][] v = actor.model.rest;
		int[][] c = actor.model.corners;
		return ModelAssembly.upward(v[0], v[1], v[2], c[0], c[1], c[2], actor.model.faces());
	}

	/** Starts drawing the creature or taking its drawing apart, as {@link CreatureBody#sketch} does. */
	private Build sketch(CreatureSketch.Kind kind, int from, int ticks)
	{
		SceneModel model = actor.model;
		float[] keys;
		if (kind == CreatureSketch.Kind.CATCH)
		{
			keys = outward();
		}
		else if (kind == CreatureSketch.Kind.RUN)
		{
			keys = upward();
			for (int i = 0; i < keys.length; i++)
				keys[i] = 1f - keys[i];
		}
		else
		{
			keys = appearing();
		}

		boolean[] shadow = CreatureSketch.shadows(model.rest[1], model.corners, model.faces(), model.colors,
			model.transparencies);
		float[] colours = kind.leaves() ? keys
			: CreatureSketch.wavy(appearing(), model.rest[0], model.rest[1], model.rest[2], model.corners[0]);
		LineArt art = LineArt.of(model.rest, model.corners, model.colors, shadow, appearing());
		boolean jar = kind == CreatureSketch.Kind.CATCH || kind == CreatureSketch.Kind.FREE;
		return new Build(new CreatureSketch(kind, look.packedPaper(), keys, colours, shadow),
			new CreatureThreads(art, kind, look, jar ? JarFlightOverlay.mouth(0, 0, 0) : null), keys, kind.leaves(),
			from, ticks);
	}

	/**
	 * Puts the creature on the ground as it is at one moment.
	 *
	 * @return the pose, for its pen lines
	 */
	private float[][] stand(CacheModels.Motion motion, int age, Build build, int tick, double size, double opacity,
		double[] place, double turn)
	{
		SceneModel model = actor.model;
		float[][] posed = model.posed(motion, age);
		if (size < 1)
		{
			float[][] small = new float[3][posed[0].length];
			for (int axis = 0; axis < 3; axis++)
			{
				for (int v = 0; v < small[axis].length; v++)
					small[axis][v] = (float) (posed[axis][v] * size);
			}

			posed = small;
		}

		short[] colours = model.colors.clone();
		byte[] clear = model.transparencies.clone();
		if (build != null && build.done(tick) < 1)
		{
			double done = build.done(tick);
			if (build.sketch != null)
				build.sketch.paint(colours, clear, null, done);
			else
				ModelAssembly.paint(colours, clear, null, build.order, build.backward ? 1 - done : done);
		}

		OpacityFade.fadeAll(clear, opacity);
		scene.add(model, posed, model.lit(colours), clear, place, turn);
		return posed;
	}

	private void lines(Graphics2D g, Build build, int tick, float[][] posed, double[] place, double turn)
	{
		if (build == null || build.threads == null || build.done(tick) >= 1)
			return;

		double[][] canvas = CreatureThreads.project(posed, posed[0].length, place, turn, scene.camera);
		build.threads.paint(g, canvas, turn, scene.camera, build.done(tick));
	}

	private static Graphics2D pen(BufferedImage picture)
	{
		Graphics2D g = picture.createGraphics();
		WindowStyle.prepare(g);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		return g;
	}

	/** Has the creature come out on the ground, stand a moment and go again, so the clip can run in a loop. */
	void appear(Clip clip) throws IOException
	{
		appear(clip, true);
	}

	/**
	 * Has the creature come out on the ground.
	 *
	 * @param clip where the frames go
	 * @param goes whether it goes again; when not, the clip is left with it standing there
	 */
	void appear(Clip clip, boolean goes) throws IOException
	{
		int first = 12;
		int ticks = look.animation() == WindowAnimation.SMOOTH ? SHOWN_TICKS
			: ModelAssembly.clientTicks(actor.model.tiles);
		int leaves = first + ticks + 130;
		Build in = look.drawn() ? sketch(CreatureSketch.Kind.APPEAR, first, ticks)
			: look.shards() ? new Build(null, null, appearing(), false, first, ticks) : null;
		Build away = look.drawn() ? sketch(CreatureSketch.Kind.RUN, leaves, TargetScript.UNBUILD_TICKS)
			: look.shards() ? new Build(null, null, upward(), true, leaves, TargetScript.UNBUILD_TICKS) : null;
		int end = leaves + (in == null ? SHOWN_TICKS : TargetScript.UNBUILD_TICKS);
		double[] place = {0, 0, 0};
		int last = goes ? end + 16 : first + ticks + 30;
		for (int tick = 0; tick < last; tick += 2)
		{
			scene.clear();
			boolean shown = tick >= first && tick < end;
			Build build = tick < leaves ? in : away;
			double opacity = in != null ? 1 : OpacityFade.opacityOf(OpacityFade.levelOf(
				Math.min(1, Math.min(tick - first, end - tick) / (double) SHOWN_TICKS)));
			float[][] posed = shown ? stand(actor.idle, tick, build, tick, 1, Math.max(0, opacity), place, facing)
				: null;
			BufferedImage picture = scene.picture();
			Graphics2D g = pen(picture);
			if (shown)
				lines(g, build, tick, posed, place, facing);

			g.dispose();
			clip.add(picture);
		}
	}

	/**
	 * Throws a jar at the creature and plays what comes of it.
	 *
	 * @param clip where the frames go
	 * @param jar the jar
	 * @param outcome what the throw leads to
	 * @param seed which of the small differences between throws this one has
	 */
	void thrown(Clip clip, JarType jar, CatchOutcome outcome, long seed) throws IOException
	{
		double[] hand = {150, -430};
		double tiles = Math.hypot(hand[0], hand[1]) / 128;
		int flight = JarFlight.flightTicks(tiles);
		int landing = JarFlight.RELEASE_TICK + flight;
		int delay = JarFlight.delay(tiles);
		BodyCatch script = new BodyCatch(outcome, false, false, delay, look.animation());
		int end = Math.max(landing + JarLanding.ticks(outcome), delay + TargetScript.end(outcome)) + 24;
		double toPlayer = Math.atan2(-hand[0], -hand[1]);
		double[][] feet = new double[JarLanding.ticks(outcome) + 1][];
		Build build = null;
		ShardStream stream = null;
		CacheModels.Motion motion = actor.idle;
		int started = 0;
		int turned = -1;
		double turnTo = facing;
		boolean gone = false;
		for (int age = 0; age < end; age++, script.tick())
		{
			int since = age - landing;
			if (script.step() == TargetScript.Step.HIT || script.step() == TargetScript.Step.ATTACK)
			{
				motion = script.step() == TargetScript.Step.HIT ? actor.defend : actor.attack;
				started = age;
			}

			if (motion != actor.idle && (motion == null || age - started >= motion.ticks()))
				motion = actor.idle;

			if (script.turn() != TargetScript.Turn.NONE)
			{
				turned = age;
				turnTo = script.turn() == TargetScript.Turn.TO_PLAYER ? toPlayer : toPlayer + Math.PI;
				motion = actor.idle;
			}

			double run = script.runTiles() * 128;
			double[] place = {-Math.sin(toPlayer + Math.PI) * run, -Math.cos(toPlayer + Math.PI) * run, 0};
			double turn = turned < 0 ? facing : facing + (turnTo - facing)
				* Easing.IN_OUT_SINE.apply(Math.min(1, (age - turned) / (double) TURN_TICKS));
			CacheModels.Motion now = run > 0 && actor.walk != null ? actor.walk : motion;
			int into = now == actor.idle ? age : now == actor.walk ? age * 2 : age - started;
			if (script.streams() && look.drawn())
				build = sketch(CreatureSketch.Kind.CATCH, age, TargetScript.STREAM_TICKS);

			if (script.streams() && look.shards())
			{
				SceneModel model = actor.model;
				stream = ShardStream.of(model.posed(now, into), model.corners, model.lit(model.colors),
					model.transparencies, place, (int) Math.round(turn / (2 * Math.PI) * ShardStream.FULL_TURN));
			}

			if (script.rebuilds())
				build = look.drawn() ? sketch(CreatureSketch.Kind.FREE, age, TargetScript.REBUILD_TICKS)
					: new Build(null, null, outward(), false, age, TargetScript.REBUILD_TICKS);

			if (script.unbuilds())
				build = look.drawn() ? sketch(CreatureSketch.Kind.RUN, age, TargetScript.UNBUILD_TICKS)
					: new Build(null, null, upward(), true, age, TargetScript.UNBUILD_TICKS);

			gone |= script.removesBody();
			if (since >= 0 && since < feet.length)
				feet[since] = scene.camera.canvas(place[0], place[1], 0);

			if (age < 6 || age % 2 != 0)
				continue;

			scene.clear();
			double size = script.size();
			boolean shown = !gone && size > 0 && script.opacity() > 0;
			float[][] posed = shown ? stand(now, into, build, age, size, script.opacity(), place, turn) : null;
			BufferedImage picture = scene.picture();
			Graphics2D g = pen(picture);
			if (shown)
				lines(g, build, age, posed, place, turn);

			if (age >= JarFlight.RELEASE_TICK && since < 0)
				fly(g, jar, hand, age, flight, tiles);

			if (since >= 0)
			{
				double streamed = TargetScript.stream(outcome, TargetScript.LAND + since);
				if (stream != null && streamed >= 0)
					ShardStreamPainter.paint(g, stream.at(streamed, JarFlightOverlay.mouth(0, 0, 0)), scene.camera);

				land(g, jar, outcome, since, seed);
				if (outcome == CatchOutcome.FLED)
					flee(g, jar, since, seed, feet, place);
			}

			g.dispose();
			clip.add(picture);
		}
	}

	private void fly(Graphics2D g, JarType jar, double[] hand, int age, int flight, double tiles)
	{
		double progress = JarFlight.progress(age, flight);
		double height = JarFlight.height(HAND, JarLiveView.PIVOT_HEIGHT, progress, JarFlight.arc(tiles));
		double tumble = JarFlight.tumble(progress, flight, SPIN_TICKS);
		double[] at = {JarFlight.between(hand[0], 0, progress), JarFlight.between(hand[1], 0, progress), -height};
		jar(g, jar, JarLiveView.flying(scene.camera, at, tumble, tumble, -hand[0], -hand[1]),
			0.5 + 0.5 * Math.sin(tumble * 2), false);
	}

	private static void jar(Graphics2D g, JarType type, JarLiveView view, double flicker, boolean empty)
	{
		if (!view.inFront())
			return;

		JarModel model = empty ? JarShapes.opened(type) : JarShapes.build(type, true);
		Rectangle area = JarRenderer.bounds(model, view);
		if (area.width < 400 && area.height < 400)
			g.drawImage(JarRenderer.render(model, view, area, 4, flicker, EDGE_ALPHA), area.x, area.y, null);
	}

	private JarShatterPainter.Fit fit(JarLiveView view)
	{
		return new JarShatterPainter.Fit(view.screen(view.view(new double[] {0, -JarLathe.PIVOT, 0})),
			view.screen(view.view(new double[] {0, JarShapes.HEIGHT - JarLathe.PIVOT, 0})));
	}

	/** Paints the jar on the ground with its cracks, pieces and burst, as {@link JarFlightOverlay} does. */
	private void land(Graphics2D g, JarType type, CatchOutcome outcome, int since, long seed)
	{
		double[] at = {0, 0, 0};
		double lean = JarLanding.tilt(outcome, since, seed);
		boolean empty = JarLanding.opened(outcome, since);
		JarLiveView view = empty
			? JarLiveView.toppled(scene.camera, at, lean, JarLanding.roll(outcome, since, seed))
			: JarLiveView.standing(scene.camera, at, lean);
		double shown = JarLanding.opacity(outcome, since);
		if (shown > 0)
		{
			Graphics2D faded = (Graphics2D) g.create();
			faded.setComposite(AlphaComposite.SrcOver.derive((float) shown));
			jar(faded, type, view, 0.5, empty);
			faded.dispose();
		}

		JarShatterPainter.Fit fit = fit(view);
		double crack = JarLanding.crack(outcome, since, seed);
		if (crack >= 0)
			JarShatterPainter.cracks(g, JarShatter.cracks(crack, seed), fit, 1);

		double shatter = JarLanding.shatter(outcome, since);
		if (shatter >= 0)
			JarShatterPainter.pieces(g, JarShatter.pieces(type, shatter, seed), fit);

		double burst = JarLanding.burst(outcome, since);
		if (burst >= 0)
		{
			double[] top = view.screen(view.view(new double[] {0, JarShapes.HEIGHT - JarLathe.PIVOT, 0}));
			JarBurstPainter.paint(g, JarBurst.at(type, false, burst, seed), top[0], top[1], fit.pixels(), 1);
		}
	}

	private void flee(Graphics2D g, JarType type, int since, long seed, double[][] feet, double[] place)
	{
		JarShatterPainter.Fit fit = fit(JarLiveView.standing(scene.camera, new double[] {0, 0, 0}, 0));
		double pop = JarLanding.pop(CatchOutcome.FLED, since);
		if (pop >= 0)
			JarShatterPainter.pieces(g, JarShatter.popped(type, pop, seed), fit);

		List<JarFlee.Puff> dust = JarFlee.dust(CatchOutcome.FLED, since, seed);
		JarFleePainter.dust(g, dust, feet, fit.pixels());
		double[] at = scene.camera.canvas(place[0], place[1], 0);
		double[] head = scene.camera.canvas(place[0], place[1], -actor.model.height());
		double[] exclaim = JarFlee.exclaim(CatchOutcome.FLED, since);
		if (exclaim != null)
			JarFleePainter.exclaim(g, head, exclaim, fit.pixels());

		double strength = JarFlee.streaks(CatchOutcome.FLED, since);
		double[] before = since >= 3 && since - 3 < feet.length ? feet[since - 3] : null;
		if (strength <= 0 || before == null)
			return;

		double dx = at[0] - before[0];
		double dy = at[1] - before[1];
		double length = Math.hypot(dx, dy);
		if (length > 0.5)
			JarFleePainter.streaks(g, at, new double[] {dx / length, dy / length}, at[1] - head[1], strength);
	}
}
