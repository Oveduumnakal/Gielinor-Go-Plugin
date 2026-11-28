/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.Animation;
import net.runelite.api.AnimationController;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.NPCComposition;
import net.runelite.api.gameval.AnimationID;

/**
 * Draws the intro's speakers as short loops of pictures, either as a talking head or standing at full height. Models
 * can only be read and posed on the game thread while logged in, so a few poses are taken each game tick and the
 * pictures are painted off that thread.
 */
final class SpeakerPortraits
{
	private static final Logger log = LoggerFactory.getLogger(SpeakerPortraits.class);

	/** How a speaker is drawn. */
	enum Style
	{
		/** The head alone, talking, as in the game's dialogue boxes. */
		CHATHEAD,
		/** The whole body, standing. */
		STANDING
	}

	/** Width and height of a picture, in pixels. */
	static final int SIZE = PortraitService.SIZE;

	private static final int WISE_OLD_MAN = 2108;
	private static final int MAN = 3106;
	private static final int POSES_PER_TICK = 2;

	/** Game ticks a model that is not loaded yet is asked for before it is given up on. */
	private static final int PATIENCE = 50;

	/** A loop asked for or being made. Only the game thread changes it. */
	private static final class Making
	{
		private final String key;
		private final IntroScript.Speaker speaker;
		private final int animationId;
		private final Style style;
		private final List<PortraitPainter.Mesh> poses = new ArrayList<>();
		private Model base;
		private Animation animation;
		private int[] frames;
		private int tries;

		private Making(String key, IntroScript.Speaker speaker, int animationId, Style style)
		{
			this.key = key;
			this.speaker = speaker;
			this.animationId = animationId;
			this.style = style;
		}
	}

	private final Client client;
	private final Executor painting;
	private final Map<String, IdleStrip> ready = new ConcurrentHashMap<>();
	private final Set<String> asked = ConcurrentHashMap.newKeySet();
	private final Set<String> failed = ConcurrentHashMap.newKeySet();
	private final Queue<Making> waiting = new ConcurrentLinkedQueue<>();
	private Making making;

	/**
	 * Creates the service.
	 *
	 * @param client the game client
	 * @param painting paints pictures off the game thread
	 */
	SpeakerPortraits(Client client, Executor painting)
	{
		this.client = client;
		this.painting = painting;
	}

	/**
	 * Gives a speaker's loop, asking for it when it is not made yet.
	 *
	 * @param speaker who
	 * @param face the face to pull; a standing speaker looks the same with every face
	 * @param style how to draw them
	 * @return the loop, or null while it is being made or when it cannot be drawn
	 */
	IdleStrip strip(IntroScript.Speaker speaker, IntroScript.Face face, Style style)
	{
		String key = key(speaker, face, style);
		IdleStrip made = ready.get(key);
		if (made == null && !failed.contains(key) && asked.add(key))
			waiting.add(new Making(key, speaker, animation(face, style), style));

		return made;
	}

	/**
	 * Tells whether a loop was given up on, so the caller can fall back.
	 *
	 * @param speaker who
	 * @param face the face
	 * @param style how they were to be drawn
	 * @return true when it cannot be drawn
	 */
	boolean failed(IntroScript.Speaker speaker, IntroScript.Face face, Style style)
	{
		return failed.contains(key(speaker, face, style));
	}

	/** Takes a few poses of the loop in hand. Called once per game tick, on the game thread. */
	void tick()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
			return;

		if (making == null)
			making = waiting.poll();

		if (making == null)
			return;

		try
		{
			if (making.base == null && !load(making))
				return;

			pose(making);
		}
		catch (RuntimeException | AssertionError e)
		{
			log.debug("Gielinor Go: could not draw a speaker", e);
			giveUp();
		}
	}

	/** Forgets every loop and request, for when the plugin stops. Call on the game thread. */
	void clear()
	{
		waiting.clear();
		making = null;
		ready.clear();
		asked.clear();
		failed.clear();
	}

	/**
	 * @param speaker who
	 * @return the NPC whose model they are
	 */
	static int npcId(IntroScript.Speaker speaker)
	{
		return speaker == IntroScript.Speaker.WOM ? WISE_OLD_MAN : MAN;
	}

	/**
	 * @param face the face to pull
	 * @param style how the speaker is drawn
	 * @return the animation played: the game's chat animation for the face, or the standing one
	 */
	static int animation(IntroScript.Face face, Style style)
	{
		if (style == Style.STANDING)
			return AnimationID.HUMAN_READY;

		switch (face)
		{
			case HAPPY:
				return AnimationID.CHATHAP1;
			case SHOCK:
				return AnimationID.CHATSHOCK1;
			case SCARED:
				return AnimationID.CHATSCARED1;
			case SAD:
				return AnimationID.CHATSAD1;
			default:
				return AnimationID.CHATNEU1;
		}
	}

	private static String key(IntroScript.Speaker speaker, IntroScript.Face face, Style style)
	{
		return speaker + ":" + style + ":" + animation(face, style);
	}

	/** @return whether the model and animation are in hand; gives up when they never will be */
	private boolean load(Making current)
	{
		Animation animation = client.loadAnimation(current.animationId);
		if (animation != null && (animation.isMayaAnim() || animation.getFrameLengths() == null))
		{
			log.debug("Gielinor Go: animation {} has no frames to sample", current.animationId);
			giveUp();
			return false;
		}

		Model base = animation == null ? null : model(npcId(current.speaker), current.style);
		if (base == null)
		{
			if (++current.tries >= PATIENCE)
				giveUp();

			return false;
		}

		current.animation = animation;
		current.base = base;
		current.frames = IdleStrip.sample(animation.getFrameLengths().length);
		return true;
	}

	private Model model(int npcId, Style style)
	{
		if (style == Style.STANDING)
		{
			NpcModels.Parts parts = NpcModels.load(client, npcId);
			return parts == null ? null : parts.scaled().light();
		}

		NPCComposition composition = client.getNpcDefinition(npcId);
		int[] ids = composition == null ? null : composition.getChatheadModels();
		if (ids == null || ids.length == 0)
			return null;

		ModelData[] loaded = new ModelData[ids.length];
		for (int i = 0; i < ids.length; i++)
		{
			loaded[i] = client.loadModelData(ids[i]);
			if (loaded[i] == null)
				return null;
		}

		ModelData whole = loaded.length == 1 ? loaded[0].shallowCopy() : client.mergeModels(loaded);
		whole.cloneVertices();
		whole.cloneColors();
		short[] from = composition.getColorToReplace();
		short[] to = composition.getColorToReplaceWith();
		for (int i = 0; from != null && to != null && i < Math.min(from.length, to.length); i++)
			whole.recolor(from[i], to[i]);

		return whole.light();
	}

	private void pose(Making current)
	{
		AnimationController controller = new AnimationController(client, current.animation);
		for (int i = 0; i < POSES_PER_TICK && current.poses.size() < current.frames.length; i++)
		{
			controller.setFrame(current.frames[current.poses.size()]);
			current.poses.add(IdleService.copy(controller.animate(current.base)));
		}

		if (current.poses.size() < current.frames.length)
			return;

		making = null;
		long[] millis = IdleStrip.millis(current.frames, current.animation.getFrameLengths());
		painting.execute(() -> paint(current.key, current.poses, millis));
	}

	private void paint(String key, List<PortraitPainter.Mesh> poses, long[] millis)
	{
		try
		{
			List<BufferedImage> pictures = poses.isEmpty() ? null : PortraitPainter.paintAll(poses, SIZE);
			if (pictures == null)
				failed.add(key);
			else
				ready.put(key, new IdleStrip(pictures, millis));
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: could not paint a speaker", e);
			failed.add(key);
		}
	}

	private void giveUp()
	{
		if (making != null)
			failed.add(making.key);

		making = null;
	}
}
