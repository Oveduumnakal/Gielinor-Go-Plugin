/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.Animation;
import net.runelite.api.AnimationController;
import net.runelite.api.Client;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.RuneLiteObject;
import net.runelite.api.coords.LocalPoint;

/**
 * A creature drawn as an object in the scene: the lead creature beside the player, or the body of a wild
 * creature. It loops a base animation (standing or walking) and can act out one move of a battle
 * on top of it: attack, get hit, or go down. A move with no animation of its own is faked with a short lunge or
 * recoil, or by laying the model on the ground. A melee attacker can also step up to its target, strike and step
 * back ({@link #meleeTurn(double, Act)}, timed by {@link TurnMotion}). Every method must be called on the game thread.
 */
final class CreatureBody extends RuneLiteObject
{
	/** How many sizes a lying body shrinks through. */
	private static final int SHRINK_STEPS = 16;

	private static final Logger log = LoggerFactory.getLogger(CreatureBody.class);

	/** One move of a battle. */
	enum Act
	{
		/** Strike at the other creature. */
		ATTACK,

		/** Strike with the second attack, such as a dragon's fire breath; the plain attack when there is none. */
		SPECIAL,

		/** React to being struck. */
		HIT,

		/** Go down and stay down until {@link CreatureBody#recover()}. */
		DEFEATED
	}

	/** What the controller does when an animation ends. */
	private enum Mode
	{
		/** Start over from the first frame. */
		LOOP,

		/** Go back to the base animation. */
		ONCE,

		/** Stay on the last frame. */
		HOLD
	}

	private final Client client;
	private final AnimationTable animations;
	private final int npcId;
	private final ModelData source;
	private final Model[] stills = new Model[OpacityFade.SOLID + 1];
	private final Model[] posables = new Model[OpacityFade.SOLID + 1];
	private final Model[] tipped = new Model[OpacityFade.SOLID + 1];
	private final int widthScale;
	private final int heightScale;
	private final double restLowest;
	private final int restLift;
	private final AnimationController controller;
	private boolean lying;
	private Model shrunk;
	private int shrunkSteps;
	private int shrunkLevel;
	private boolean defeated;
	private double size = 1.0;
	private int level = OpacityFade.SOLID;
	private Mode mode = Mode.LOOP;
	private int base = AnimationTable.NONE;
	private int playing = AnimationTable.NONE;
	private int lungeAge = BattleTimeline.LUNGE_TICKS;
	private double lungeTiles;
	private int turnAge = TurnMotion.TURN_TICKS;
	private double turnDistance;
	private Act turnAct = Act.ATTACK;
	private boolean turnWalking;
	private boolean turnStruck;
	private int restBase = AnimationTable.NONE;
	private int liveIdle = AnimationTable.NONE;
	private int liveWalk = AnimationTable.NONE;
	private double settleFrom;
	private int settleAge = TurnMotion.SETTLE_TICKS;
	private int drawnHeight;
	private final int tiles;
	private float[] buildOrder;
	private float[] rebuildOrder;
	private float[] unbuildOrder;
	private float[] buildKeys;
	private boolean buildBackward;
	private boolean unbuilt;
	private int buildAge = -1;
	private int buildTicks;
	private int buildSteps;
	private int buildStep = -1;
	private int buildLevel = -1;
	private ModelData buildData;
	private Model buildStill;
	private CreatureSketch sketch;
	private CreatureThreads threads;
	private LineArt lineArt;
	private boolean[] shadow;

	private CreatureBody(Client client, AnimationTable animations, int npcId, int tiles, ModelData source,
		Model still, Model posable, int widthScale, int heightScale)
	{
		super(client);
		this.client = client;
		this.animations = animations;
		this.npcId = npcId;
		this.tiles = tiles;
		this.source = source;
		this.stills[OpacityFade.SOLID] = still;
		this.posables[OpacityFade.SOLID] = posable;
		this.widthScale = widthScale;
		this.heightScale = heightScale;
		this.restLowest = BodyLift.restLowest(source.getVerticesY(), source.getVerticesCount());
		this.restLift = BodyLift.lift(restLowest, heightScale);
		this.controller = new AnimationController(client, (Animation) null);
		this.controller.setOnFinished(this::finished);
	}

	/**
	 * Builds the object from an NPC's parts. The object is not in the scene until it is made active.
	 *
	 * @param client the game client
	 * @param animations the animation ids of each NPC
	 * @param parts the NPC's merged and recoloured model; this keeps it, so the caller must not change it again
	 * @param widthScale how wide to draw it, where {@link NpcModels#NORMAL_SCALE} is as modelled
	 * @param heightScale how tall to draw it, where {@link NpcModels#NORMAL_SCALE} is as modelled
	 * @return the body, or null when the model cannot be lit
	 */
	static CreatureBody create(Client client, AnimationTable animations, NpcModels.Parts parts, int widthScale,
		int heightScale)
	{
		ModelData data = parts.data();
		int lift = BodyLift.liftFor(data.getVerticesY(), data.getVerticesCount(), heightScale);
		Model still = data.shallowCopy()
			.cloneVertices()
			.scale(widthScale, heightScale, widthScale)
			.translate(0, -lift, 0)
			.light();
		Model posable = data.light();
		if (still == null || posable == null)
			return null;

		CreatureBody body = new CreatureBody(client, animations, parts.npcId(), parts.size(), data, still, posable,
			widthScale, heightScale);
		if (lift > 0)
			log.debug("Gielinor Go: lifted NPC {} by {} units", parts.npcId(), lift);

		body.setModel(posable);
		body.setAnimationController(body.controller);
		return body;
	}

	/**
	 * Builds a creature as it is drawn beside the player: the way a boss pet is a small copy of its boss, at
	 * {@link FollowerService#SHOWN_SIZE} of the size that fits ({@link FollowerService#fit(int, double, double)}).
	 * Each NPC id of the species is tried in turn, as the portraits do, until one has a model.
	 *
	 * @param client the game client
	 * @param animations the animation ids of each NPC
	 * @param species the species
	 * @param gilded whether to paint it gold
	 * @return the body, standing still with its idle animation and not yet in the scene, or null when no NPC id of
	 *     the species can be drawn
	 */
	static CreatureBody petSized(Client client, AnimationTable animations, Species species, boolean gilded)
	{
		return petSized(client, animations, species, 0, gilded);
	}

	/**
	 * Builds a creature as it is drawn beside the player, as the NPC variant it was caught as. That NPC id is tried
	 * first, then the others of the species in their order, so a variant that cannot be drawn still gives a body.
	 *
	 * @param client the game client
	 * @param animations the animation ids of each NPC
	 * @param species the species
	 * @param preferred the NPC id to draw first, or 0 for the species' first; see {@link Species#npcIdFor(int)}
	 * @param gilded whether to paint it gold
	 * @return the body, or null when no NPC id of the species can be drawn
	 */
	static CreatureBody petSized(Client client, AnimationTable animations, Species species, int preferred,
		boolean gilded)
	{
		for (int npcId : PortraitService.tryOrder(species, preferred))
		{
			try
			{
				CreatureBody body = petSized(client, animations, npcId, gilded);
				if (body != null)
					return body;
			}
			catch (RuntimeException | AssertionError e)
			{
				log.debug("Gielinor Go: could not build a creature from NPC {}", npcId, e);
			}
		}

		return null;
	}

	private static CreatureBody petSized(Client client, AnimationTable animations, int npcId, boolean gilded)
	{
		NpcModels.Parts parts = NpcModels.load(client, npcId);
		if (parts == null)
			return null;

		ModelData data = parts.data();
		if (gilded)
			FollowerService.gild(data);

		double factor = FollowerService.SHOWN_SIZE * FollowerService.fit(parts.size(),
			FollowerService.reachOf(data) * parts.widthScale() / NpcModels.NORMAL_SCALE,
			FollowerService.heightOf(data) * parts.heightScale() / NpcModels.NORMAL_SCALE);
		int widthScale = Math.max(1, (int) Math.round(parts.widthScale() * factor));
		int heightScale = Math.max(1, (int) Math.round(parts.heightScale() * factor));
		CreatureBody body = create(client, animations, parts, widthScale, heightScale);
		if (body == null)
			return null;

		body.drawnHeight = (int) Math.round(FollowerService.heightOf(data) * heightScale / NpcModels.NORMAL_SCALE)
			+ body.restLift;
		body.setBase(animations.idle(parts.npcId()));
		return body;
	}

	/**
	 * Builds a person as the game draws them, at the size the NPC is modelled, with its stand animation.
	 *
	 * @param client the game client
	 * @param animations the animation ids of each NPC
	 * @param npcId the NPC id
	 * @return the body, standing and not yet in the scene, or null when the NPC has no model
	 */
	static CreatureBody fullSized(Client client, AnimationTable animations, int npcId)
	{
		NpcModels.Parts parts = NpcModels.load(client, npcId);
		if (parts == null)
			return null;

		ModelData data = parts.data();
		CreatureBody body = create(client, animations, parts, parts.widthScale(), parts.heightScale());
		if (body == null)
			return null;

		body.drawnHeight = (int) Math.round(FollowerService.heightOf(data) * parts.heightScale()
			/ NpcModels.NORMAL_SCALE) + body.restLift;
		body.setBase(animations.idle(parts.npcId()));
		return body;
	}

	/**
	 * Remembers the stand and walk animations of the live NPC this body is a copy of, for an NPC id the animation
	 * table has no row for. They are kept for a body that is built again after the NPC is gone.
	 *
	 * @param idle the stand animation id, or {@link AnimationTable#NONE}
	 * @param walk the walk animation id, or {@link AnimationTable#NONE}
	 */
	void useAnimations(int idle, int walk)
	{
		liveIdle = idle;
		liveWalk = walk;
	}

	/** @return the stand animation of the live NPC, from {@link #useAnimations}, or {@link AnimationTable#NONE} */
	int liveIdle()
	{
		return liveIdle;
	}

	/** @return the walk animation of the live NPC, from {@link #useAnimations}, or {@link AnimationTable#NONE} */
	int liveWalk()
	{
		return liveWalk;
	}

	/** @return the stand animation: the table's, or the live NPC's when the table has no row for the NPC id */
	int standAnimation()
	{
		return animations.idle(npcId, liveIdle);
	}

	/** @return the walk animation: the table's, or the live NPC's when the table has no row for the NPC id */
	int walkAnimation()
	{
		return animations.walk(npcId, liveWalk, liveIdle);
	}

	/**
	 * @return how large the body is drawn compared with the real monster, as its width scale over
	 *     {@link NpcModels#NORMAL_SCALE}: the shrink it is shown at times its species' size
	 */
	double drawScale()
	{
		return (double) widthScale / NpcModels.NORMAL_SCALE;
	}

	/** @return how far the body is lifted so it stands on the ground, in scene units, 0 when it already does */
	int liftUnits()
	{
		return restLift;
	}

	/** @return how tall the body is drawn, in scene units, when it was made by {@link #petSized}; else 0 */
	int drawnHeight()
	{
		return drawnHeight;
	}

	/**
	 * Sets how much of the body can be seen. Opacity 1 draws the plain model; anything between draws a private
	 * see-through copy, built the first time that level is shown, and 0 draws nothing ({@link #visible()}). The
	 * shared model is never changed.
	 *
	 * @param opacity from 0 (unseen) to 1 (solid)
	 * @throws IllegalStateException when the model for that opacity cannot be built
	 */
	void setOpacity(double opacity)
	{
		int wanted = OpacityFade.levelOf(opacity);
		if (wanted == level)
			return;

		if (wanted != OpacityFade.HIDDEN)
			build(wanted);

		level = wanted;
		if (assembling())
			showBuild();
		else if (wanted != OpacityFade.HIDDEN)
			setModel(posables[wanted]);
	}

	/**
	 * Has the body come out as the animation picked does it: built up from its triangles in Tessellation, drawn in
	 * Sketch. In Smooth nothing is done, as its opacity fades it in.
	 *
	 * @param look how creatures come and go
	 */
	void appear(CreatureLook look)
	{
		if (look.shards())
			assemble();
		else if (look.drawn() && !lying && !defeated)
			sketch(CreatureSketch.Kind.APPEAR, look, ModelAssembly.clientTicks(tiles));
	}

	/**
	 * Starts to draw the body, or to take its drawing apart, as Sketch does: {@link CreatureSketch} sets what its faces
	 * show and {@link #drawLines} draws its lines. It goes on playing its animation meanwhile, and a body that is down
	 * is drawn lying. One whose model cannot be read is whole, or gone, at once.
	 *
	 * @param kind what is being drawn
	 * @param look the colours it is drawn with
	 * @param ticks how long it takes, in client ticks
	 */
	void sketch(CreatureSketch.Kind kind, CreatureLook look, int ticks)
	{
		endBuild();
		try
		{
			float[] keys = sketchOrder(kind);
			int[][] corners = {source.getFaceIndices1(), source.getFaceIndices2(), source.getFaceIndices3()};
			if (shadow == null)
				shadow = CreatureSketch.shadows(source.getVerticesY(), corners, keys.length, source.getFaceColors(),
					source.getFaceTransparencies());

			if (lineArt == null)
			{
				float[][] vertices = {source.getVerticesX(), source.getVerticesY(), source.getVerticesZ()};
				lineArt = LineArt.of(vertices, corners, source.getFaceColors(), shadow,
					sketchOrder(CreatureSketch.Kind.APPEAR));
			}

			boolean washes = !kind.leaves();
			float[] colourKeys = washes ? CreatureSketch.wavy(sketchOrder(CreatureSketch.Kind.APPEAR),
				source.getVerticesX(), source.getVerticesY(), source.getVerticesZ(), corners[0]) : keys;
			CreatureSketch started = new CreatureSketch(kind, look.packedPaper(), keys, colourKeys, shadow);
			LocalPoint at = getLocation();
			boolean jar = kind == CreatureSketch.Kind.CATCH || kind == CreatureSketch.Kind.FREE;
			double[] mouth = jar && at != null ? JarFlightOverlay.mouth(at.getX(), at.getY(), getZ()) : null;
			threads = new CreatureThreads(lineArt, kind, look, mouth);
			sketch = started;
			startBuild(keys, ticks, kind.leaves());
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not draw NPC {}", npcId, e);
			endBuild();
			unbuilt = kind.leaves();
		}
	}

	private float[] sketchOrder(CreatureSketch.Kind kind)
	{
		if (kind == CreatureSketch.Kind.CATCH)
			return ModelAssembly.outward(source.getVerticesX(), source.getVerticesY(), source.getVerticesZ(),
				source.getFaceIndices1(), source.getFaceIndices2(), source.getFaceIndices3(), source.getFaceCount());

		if (kind == CreatureSketch.Kind.RUN)
		{
			float[] order = ModelAssembly.upward(source.getVerticesX(), source.getVerticesY(), source.getVerticesZ(),
				source.getFaceIndices1(), source.getFaceIndices2(), source.getFaceIndices3(), source.getFaceCount());
			for (int face = 0; face < order.length; face++)
				order[face] = 1f - order[face];

			return order;
		}

		return ModelAssembly.order(source.getVerticesX(), source.getVerticesY(), source.getVerticesZ(),
			source.getFaceIndices1(), source.getFaceIndices2(), source.getFaceIndices3(), source.getFaceCount());
	}

	/** @return whether the body has lines to draw now ({@link #drawLines}) */
	boolean sketching()
	{
		return sketch != null && threads != null && assembling();
	}

	/**
	 * Draws the body's lines over it as they are now.
	 *
	 * @param graphics the canvas
	 * @param camera the game's camera
	 */
	void drawLines(Graphics2D graphics, JarLiveView.Camera camera)
	{
		LocalPoint at = getLocation();
		Model posed = getModel();
		if (at == null || posed == null || !sketching())
			return;

		float[][] vertices = {posed.getVerticesX(), posed.getVerticesY(), posed.getVerticesZ()};
		double turn = getOrientation() * 2 * Math.PI / ShardStream.FULL_TURN;
		double[][] canvas = CreatureThreads.project(vertices, posed.getVerticesCount(),
			new double[] {at.getX(), at.getY(), getZ()}, turn, camera);
		threads.paint(graphics, canvas, turn, camera, Math.min(1.0, buildAge / (double) buildTicks));
	}

	/** Gives up on the lines of the drawing under way; the rest of it goes on. */
	void dropLines()
	{
		threads = null;
	}

	/**
	 * Starts the build-up: the body grows out of its own triangles from the ground up over a time that suits its size
	 * ({@link ModelAssembly#seconds(int)}), the growing front glowing in its own colours. It goes on playing its
	 * animation meanwhile, and stands whole when the build ends. A body that is down, or whose model cannot be read,
	 * appears whole at once.
	 */
	void assemble()
	{
		if (lying || defeated)
			return;

		try
		{
			if (buildOrder == null)
				buildOrder = ModelAssembly.varied(source.getVerticesX(), source.getVerticesY(), source.getVerticesZ(),
					source.getFaceIndices1(), source.getFaceIndices2(), source.getFaceIndices3(),
					source.getFaceCount(), System.nanoTime());
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not work out how NPC {} builds up", npcId, e);
			return;
		}

		sketch = null;
		startBuild(buildOrder, ModelAssembly.clientTicks(tiles), false);
	}

	/**
	 * Rebuilds the body out of its own triangles outward from a jar at its feet ({@link ModelAssembly#outward}), as a
	 * creature that gets out of a jar does in a Tessellation look. A body that is down, or whose model cannot be read,
	 * is shown whole at once.
	 *
	 * @param ticks how long the rebuild takes, in client ticks
	 */
	void rebuild(int ticks)
	{
		if (lying || defeated)
			return;

		try
		{
			if (rebuildOrder == null)
				rebuildOrder = ModelAssembly.outward(source.getVerticesX(), source.getVerticesY(),
					source.getVerticesZ(), source.getFaceIndices1(), source.getFaceIndices2(),
					source.getFaceIndices3(), source.getFaceCount());
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not work out how NPC {} rebuilds", npcId, e);
			endBuild();
			return;
		}

		sketch = null;
		startBuild(rebuildOrder, ticks, false);
	}

	/**
	 * Takes the body apart from the head down ({@link ModelAssembly#upward} played backward), each triangle glowing
	 * in its own colour before it goes, as a fleeing creature does in a Tessellation look. Once it is done the body is
	 * out of sight ({@link #visible()}). A body that is down, or whose model cannot be read, goes out of sight at once.
	 *
	 * @param ticks how long it takes, in client ticks
	 */
	void unbuild(int ticks)
	{
		if (lying || defeated)
		{
			endBuild();
			unbuilt = true;
			return;
		}

		try
		{
			if (unbuildOrder == null)
				unbuildOrder = ModelAssembly.upward(source.getVerticesX(), source.getVerticesY(),
					source.getVerticesZ(), source.getFaceIndices1(), source.getFaceIndices2(),
					source.getFaceIndices3(), source.getFaceCount());
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: NPC {} goes at once instead of unbuilding", npcId, e);
			endBuild();
			unbuilt = true;
			return;
		}

		sketch = null;
		startBuild(unbuildOrder, ticks, true);
	}

	/**
	 * Hurries a build-up that is under way, as when a jar is thrown at a creature still building: the rest of it
	 * plays from where it is, glow and all, within the given time ({@link ModelAssembly#rush}). Does nothing while
	 * the body is not building, or is being taken apart.
	 *
	 * @param ticks client ticks the rest of the build may take
	 */
	void rushBuild(int ticks)
	{
		if (!assembling() || buildBackward)
			return;

		int[] rushed = ModelAssembly.rush(buildAge, buildTicks, ticks);
		buildAge = rushed[0];
		buildTicks = rushed[1];
		showBuild();
	}

	/**
	 * Starts a build: forward it grows the body in the order given, backward it takes it apart in the reverse order.
	 *
	 * @param keys when each face starts, from 0 to 1
	 * @param ticks how long it takes, in client ticks
	 * @param backward whether the body is taken apart instead of built
	 */
	private void startBuild(float[] keys, int ticks, boolean backward)
	{
		buildKeys = keys;
		buildBackward = backward;
		unbuilt = false;
		buildTicks = ticks;
		buildSteps = ModelAssembly.steps(buildTicks);
		buildAge = 0;
		buildStep = -1;
		showBuild();
	}

	/** @return whether the body is building itself up ({@link #assemble()}) */
	boolean assembling()
	{
		return buildAge >= 0;
	}

	/** Moves the build-up on by one client tick. */
	private void advanceBuild()
	{
		if (buildAge < 0)
			return;

		buildAge++;
		showBuild();
	}

	/**
	 * Shows the step of the build-up that is due, making its model when the step or the opacity has changed. The
	 * build ends when its time is up, or at once when a step cannot be made.
	 */
	private void showBuild()
	{
		int step = ModelAssembly.stepAt(buildAge, buildTicks, buildSteps);
		if (step >= buildSteps)
		{
			unbuilt = buildBackward;
			endBuild();
			return;
		}

		if (level == OpacityFade.HIDDEN || (step == buildStep && level == buildLevel))
			return;

		try
		{
			ModelData data = builtData(step);
			Model posable = data.light();
			if (posable == null)
			{
				endBuild();
				return;
			}

			buildData = data;
			buildStill = null;
			buildStep = step;
			buildLevel = level;
			setModel(posable);
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not build up NPC {}", npcId, e);
			endBuild();
		}
	}

	/** Ends the build-up, so the body stands whole. */
	private void endBuild()
	{
		boolean was = buildAge >= 0;
		buildAge = -1;
		buildStep = -1;
		buildLevel = -1;
		buildData = null;
		buildStill = null;
		sketch = null;
		threads = null;
		if (was && level != OpacityFade.HIDDEN && posables[level] != null)
			setModel(posables[level]);
	}

	/**
	 * @param step the step of the build-up
	 * @return a private copy of the model at the current opacity, with the faces of that step hidden, glowing or
	 *     settled
	 */
	private ModelData builtData(int step)
	{
		ModelData copy = faded(level).shallowCopy();
		copy.cloneColors();
		copy.cloneTransparencies(true);
		byte[] faces = copy.getFaceTransparencies();
		if (faces == null)
			throw new IllegalStateException("no transparencies to build up with");

		double done = step / (double) buildSteps;
		if (sketch != null)
		{
			if (copy.getFaceTextures() != null)
				copy.cloneTextures();

			sketch.paint(copy.getFaceColors(), faces, copy.getFaceTextures(), done);
			return copy;
		}

		ModelAssembly.paint(copy.getFaceColors(), faces, copy.getFaceTextures(), buildKeys,
			buildBackward ? 1.0 - done : done);
		return copy;
	}

	/** @return the model of the build-up's step standing still, scaled here; made the first time it is drawn */
	private Model buildStillNow()
	{
		if (buildStill == null && buildData != null)
		{
			try
			{
				buildStill = buildData.shallowCopy()
					.cloneVertices()
					.scale(widthScale, heightScale, widthScale)
					.translate(0, -restLift, 0)
					.light();
			}
			catch (RuntimeException | AssertionError e)
			{
				log.debug("Gielinor Go: could not build up NPC {} standing still", npcId, e);
				endBuild();
			}
		}

		return buildStill != null ? buildStill : stillNow();
	}

	/**
	 * Builds what a level still lacks, and nothing that is already built. The model that stands still is not built
	 * here; {@link #stillNow()} makes it the first time it is drawn.
	 *
	 * @param wanted the level, below solid or solid
	 */
	private void build(int wanted)
	{
		boolean needTip = lying && tipped[wanted] == null;
		if (posables[wanted] != null && !needTip)
			return;

		ModelData data = faded(wanted);
		if (posables[wanted] == null)
			posables[wanted] = data.light();

		if (posables[wanted] == null)
			throw new IllegalStateException("no model for level " + wanted);

		if (needTip)
			tipped[wanted] = lieDown(data);
	}

	/**
	 * Sets how big the body is drawn compared with its own size. The scaling is done after the pose each frame, as
	 * shrinking before posing makes the model come apart. A body that stands with no animation cannot be resized,
	 * as its plain model is shared; it keeps its size until size 0 takes it out of sight ({@link #visible()}).
	 *
	 * @param factor 1 for its own size down to 0 for nothing; values outside that are clamped
	 */
	void setSize(double factor)
	{
		size = Math.max(0.0, Math.min(1.0, factor));
	}

	/**
	 * @return whether any of the body is drawn: false while it is fully faded out, has shrunk to nothing or has been
	 *     taken apart ({@link #unbuild})
	 */
	boolean visible()
	{
		return level != OpacityFade.HIDDEN && size > 0.0 && !unbuilt;
	}

	/** @return the id of the NPC this body shows */
	int npcId()
	{
		return npcId;
	}

	/**
	 * Sets the animation that plays over and over when nothing else does. One that already plays is left alone, so
	 * it does not restart every tick.
	 *
	 * @param animationId the animation, or {@link AnimationTable#NONE} to stand still
	 */
	void setBase(int animationId)
	{
		if (turnAge < TurnMotion.TURN_TICKS)
		{
			restBase = animationId;
			if (!turnWalking)
				applyBase(animationId);

			return;
		}

		applyBase(animationId);
	}

	private void applyBase(int animationId)
	{
		base = animationId;
		if (mode != Mode.LOOP)
			return;

		boolean running = animationId == AnimationTable.NONE || controller.getAnimation() != null;
		if (animationId == playing && running)
			return;

		playing = animationId;
		controller.setAnimation(animation(animationId));
	}

	/**
	 * Acts out one move of a battle.
	 *
	 * @param act the move
	 */
	void act(Act act)
	{
		lying = false;
		defeated = false;
		lungeAge = BattleTimeline.LUNGE_TICKS;
		cancelTurn();
		switch (act)
		{
			case ATTACK:
			case SPECIAL:
				if (!attackPose(act))
					lunge(BattleTimeline.LUNGE_TILES);

				break;

			case HIT:
				if (!pose(animations.defend(npcId), Mode.ONCE))
					lunge(-BattleTimeline.RECOIL_TILES);

				break;

			default:
				endBuild();
				defeated = pose(animations.death(npcId), Mode.HOLD);
				if (!defeated)
					layDown();

				break;
		}
	}

	/**
	 * Tells how long the animation of a move runs, so a battle can wait for it to end.
	 *
	 * @param act the move
	 * @return the animation's length in client ticks (20 ms each), 0 when the move has no animation of its own or
	 *     it cannot be read
	 */
	int actTicks(Act act)
	{
		try
		{
			switch (act)
			{
				case ATTACK:
					return ticksOf(animations.attack(npcId));

				case SPECIAL:
					int second = ticksOf(animations.secondAttack(npcId));
					return second > 0 ? second : ticksOf(animations.attack(npcId));

				case HIT:
					return ticksOf(animations.defend(npcId));

				default:
					return 0;
			}
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not read an animation length", e);
			return 0;
		}
	}

	private int ticksOf(int animationId)
	{
		Animation animation = animationId == AnimationTable.NONE ? null : client.loadAnimation(animationId);
		return animation == null ? 0 : length(animation);
	}

	/**
	 * Tells how long an animation runs. A Maya animation has no frame lengths: its duration is in client ticks.
	 *
	 * @param animation the animation
	 * @return the length in client ticks (20 ms each)
	 */
	static int length(Animation animation)
	{
		if (animation.isMayaAnim())
			return Math.max(0, animation.getDuration());

		return AttackLength.clientTicks(animation.getFrameLengths());
	}

	/**
	 * Steps up to the target, strikes and steps back, as {@link TurnMotion} times it: it walks along the way it
	 * faces, its attack animation starts at {@link TurnMotion#strikeTick()}, and it is back on its spot when
	 * {@link TurnMotion#TURN_TICKS} client ticks are up. It keeps facing the target all the way, so on the way back
	 * it backs away. The walk is shown with the creature's walking animation, and a creature with no attack
	 * animation simply walks in and out. {@link #push()} gives the distance while the turn runs.
	 *
	 * @param distance how far it steps, in tiles
	 * @param act the attack: {@link Act#ATTACK}, or {@link Act#SPECIAL} for its second attack
	 */
	void meleeTurn(double distance, Act act)
	{
		cancelTurn();
		lying = false;
		defeated = false;
		lungeAge = BattleTimeline.LUNGE_TICKS;
		restBase = base;
		turnDistance = distance;
		turnAct = act;
		turnStruck = false;
		turnAge = 0;
	}

	/** @return whether a melee turn is running: the body is stepping up, striking or stepping back */
	boolean turning()
	{
		return turnAge < TurnMotion.TURN_TICKS;
	}

	/**
	 * Cuts a melee turn short, for a catch thrown mid-turn: the body does not freeze where it is, it eases back to
	 * its own spot over {@link TurnMotion#SETTLE_TICKS} client ticks. Does nothing when no turn is running.
	 */
	void endTurn()
	{
		if (!turning())
			return;

		double from = push();
		cancelTurn();
		settleFrom = from;
		settleAge = 0;
	}

	/** Forgets the melee turn at once, and the walk that came with it. */
	private void cancelTurn()
	{
		if (turnWalking)
			base = restBase;

		turnWalking = false;
		turnAge = TurnMotion.TURN_TICKS;
		settleAge = TurnMotion.SETTLE_TICKS;
	}

	private boolean attackPose(Act act)
	{
		if (act == Act.SPECIAL && pose(animations.secondAttack(npcId), Mode.ONCE))
			return true;

		return pose(animations.attack(npcId), Mode.ONCE);
	}

	/**
	 * Moves a melee turn on by one client tick: switches between walking and standing, and starts the strike.
	 */
	private void advanceTurn()
	{
		turnAge++;
		boolean walking = turnAge < TurnMotion.TURN_TICKS && TurnMotion.walking(turnAge);
		if (walking != turnWalking)
		{
			turnWalking = walking;
			applyBase(walking ? walkAnimation() : restBase);
		}

		if (!turnStruck && turnAge >= TurnMotion.strikeTick())
		{
			turnStruck = true;
			attackPose(turnAct);
		}
	}

	/** Gets up after being defeated, or stops whatever move is playing, and goes back to the base animation. */
	void recover()
	{
		cancelTurn();
		lying = false;
		defeated = false;
		lungeAge = BattleTimeline.LUNGE_TICKS;
		mode = Mode.LOOP;
		playing = base;
		controller.setAnimation(animation(base));
	}

	/** Moves the build-up, lunge, recoil or melee turn on by one client tick. */
	void clientTick()
	{
		advanceBuild();
		if (lungeAge < BattleTimeline.LUNGE_TICKS)
			lungeAge++;

		if (settleAge < TurnMotion.SETTLE_TICKS)
			settleAge++;

		if (turning())
			advanceTurn();
	}

	/**
	 * @return how far the body is pushed along the way it faces right now, in tiles; negative is backward. While a
	 *     melee turn runs it is the step in and out, after a cut-off turn the way back to its spot, else the lunge
	 */
	double push()
	{
		if (turning())
			return TurnMotion.offset(turnAge, turnDistance);

		if (settleAge < TurnMotion.SETTLE_TICKS)
			return TurnMotion.settle(settleFrom, settleAge);

		return BattleTimeline.lunge(lungeAge, lungeTiles);
	}

	/** @return whether the body is laid on the ground because its creature has no death animation */
	boolean lyingDown()
	{
		return lying;
	}

	/** @return whether the creature was put down, holding its death animation or tipped onto the ground */
	boolean felled()
	{
		return lying || defeated;
	}

	/**
	 * Gives the model to hit-test a click against. It is a model that already exists and is never changed here: the
	 * body tipped onto the ground while it lies down, else the body standing still. An animation that is playing is
	 * not followed, so a death animation that lays the model down is covered by the tile it stands on instead.
	 *
	 * @return the model, or null when none is built
	 */
	Model hitModel()
	{
		if (lying && tipped[level] != null)
			return tipped[level];

		return stillNow();
	}

	@Override
	public Model getModel()
	{
		if (lying)
			return lyingNow();

		if (controller.getAnimation() == null)
			return drawnStill();

		Model posed = super.getModel();
		if (posed == null || posed == getBaseModel())
			return drawnStill();

		int wide = Math.max(1, (int) Math.round(widthScale * size));
		int tall = Math.max(1, (int) Math.round(heightScale * size));
		if (wide != NpcModels.NORMAL_SCALE || tall != NpcModels.NORMAL_SCALE)
			posed.scale(wide, tall, wide);

		restOnTheGround(posed, tall);
		return posed;
	}

	/**
	 * The model of a body that lies down, at the size it is drawn now. The tipped model of a level is cached and shared
	 * between frames, so a shrinking body gets a model of its own, built again only when it has shrunk by another step.
	 */
	private Model lyingNow()
	{
		if (sketch != null && assembling())
			return sketchLyingNow();

		Model full = tipped[level] != null ? tipped[level] : stillNow();
		int steps = (int) Math.ceil(size * SHRINK_STEPS);
		if (steps >= SHRINK_STEPS || steps <= 0 || tipped[level] == null)
			return full;

		if (shrunk == null || steps != shrunkSteps || level != shrunkLevel)
		{
			try
			{
				shrunk = lieDown(faded(level), steps / (double) SHRINK_STEPS);
				shrunkSteps = steps;
				shrunkLevel = level;
			}
			catch (RuntimeException | AssertionError e)
			{
				log.debug("Gielinor Go: could not shrink NPC {}", npcId, e);
				return full;
			}
		}

		return shrunk != null ? shrunk : full;
	}

	private Model sketchLyingNow()
	{
		if (buildStill == null && buildData != null)
			buildStill = lieDown(buildData);

		return buildStill != null ? buildStill : stillNow();
	}

	/**
	 * Lifts a posed body onto the ground. A defeated body is rested on it by its lowest vertex every frame, so a death
	 * animation that sinks it does not take it under the floor; this replaces the rest lift while it lies there. Any
	 * other pose gets the rest lift, so a hop still leaves the ground. Never throws: on a failure the body is drawn as
	 * it is.
	 *
	 * @param posed the posed copy of the model, already scaled
	 * @param tall the height it was scaled to
	 */
	private void restOnTheGround(Model posed, int tall)
	{
		try
		{
			int lift = defeated
				? BodyLift.restOnGround(posed.getVerticesY(), posed.getVerticesCount())
				: BodyLift.lift(restLowest, tall);
			if (lift > 0)
				posed.translate(0, -lift, 0);
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not rest NPC {} on the ground", npcId, e);
		}
	}

	private void layDown()
	{
		lying = true;
		if (level != OpacityFade.HIDDEN && tipped[level] == null)
			tipped[level] = lieDown(faded(level));
	}

	private boolean pose(int animationId, Mode how)
	{
		Animation animation = animationId == AnimationTable.NONE ? null : client.loadAnimation(animationId);
		if (animation == null)
			return false;

		mode = how;
		playing = animationId;
		controller.setAnimation(animation);
		return true;
	}

	private void lunge(double tiles)
	{
		lungeTiles = tiles;
		lungeAge = 0;
	}

	/**
	 * Called by the controller when an animation reaches its end. Frames are numbered from 0, so the last is one
	 * less than their count.
	 *
	 * @param finished the controller
	 */
	private void finished(AnimationController finished)
	{
		if (mode == Mode.HOLD)
		{
			hold(finished);
			return;
		}

		if (mode == Mode.ONCE)
		{
			mode = Mode.LOOP;
			playing = base;
			finished.setAnimation(animation(base));
			return;
		}

		restart(finished);
	}

	/**
	 * Starts a controller's animation over. Reset zeroes both the frame and the elapsed time, so the game's tick loop
	 * cannot spin on a leftover.
	 *
	 * @param controller the controller whose animation just ended
	 */
	static void restart(AnimationController controller)
	{
		controller.reset();
	}

	/**
	 * Keeps a controller on the last frame of its animation. Used as the controller's end-of-animation callback,
	 * it is called again each time the animation would end, so the creature stays down. The controller is reset
	 * first, which zeroes its elapsed time: the game's tick loop runs while the elapsed time exceeds the length of
	 * the current frame, so a last frame of length 0 would otherwise spin forever.
	 *
	 * @param controller the controller whose animation just ended
	 */
	static void hold(AnimationController controller)
	{
		Animation animation = controller.getAnimation();
		if (animation == null)
			return;

		controller.reset();
		controller.setFrame(Math.max(0, lastFrame(animation)));
	}

	private static int lastFrame(Animation animation)
	{
		return animation.isMayaAnim() ? animation.getDuration() - 1 : animation.getFrameLengths().length - 1;
	}

	private Animation animation(int animationId)
	{
		return animationId == AnimationTable.NONE ? null : client.loadAnimation(animationId);
	}

	/** @return the model to draw while the body stands with no animation: the build-up's step while it builds */
	private Model drawnStill()
	{
		return assembling() ? buildStillNow() : stillNow();
	}

	private Model stillNow()
	{
		if (stills[level] == null && level != OpacityFade.HIDDEN)
			stills[level] = stillAt(level);

		return stills[level] != null ? stills[level] : stills[OpacityFade.SOLID];
	}

	/**
	 * @param wanted the level
	 * @return the model that stands still at that level, scaled here; null if it cannot be built
	 */
	private Model stillAt(int wanted)
	{
		try
		{
			return faded(wanted).shallowCopy()
				.cloneVertices()
				.scale(widthScale, heightScale, widthScale)
				.translate(0, -restLift, 0)
				.light();
		}
		catch (RuntimeException | AssertionError e)
		{
			return null;
		}
	}

	/**
	 * @param wanted the level
	 * @return the source model, or for a see-through level a private copy of it with its faces faded
	 */
	private ModelData faded(int wanted)
	{
		if (wanted == OpacityFade.SOLID)
			return source;

		ModelData copy = source.shallowCopy();
		copy.cloneTransparencies(true);
		byte[] faces = copy.getFaceTransparencies();
		if (faces == null)
			throw new IllegalStateException("no transparencies for level " + wanted);

		OpacityFade.fadeAll(faces, OpacityFade.opacityOf(wanted));
		return copy;
	}

	/**
	 * @param data the model at the level being built
	 * @return the creature tipped onto the ground, made on a private copy of the model; null if it cannot be lit
	 */
	private Model lieDown(ModelData data)
	{
		return lieDown(data, 1.0);
	}

	private Model lieDown(ModelData data, double factor)
	{
		int wide = Math.max(1, (int) Math.round(widthScale * factor));
		int tall = Math.max(1, (int) Math.round(heightScale * factor));
		ModelData copy = data.shallowCopy()
			.cloneVertices()
			.scale(wide, tall, wide);
		ModelTilt.lieDown(copy.getVerticesY(), copy.getVerticesZ(), copy.getVerticesCount());
		return copy.light();
	}
}
