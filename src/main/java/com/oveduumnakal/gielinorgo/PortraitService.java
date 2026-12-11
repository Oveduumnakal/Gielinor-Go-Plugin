/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.runelite.api.Animation;
import net.runelite.api.AnimationController;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Model;
import net.runelite.client.callback.ClientThread;

/**
 * Draws and remembers creature pictures. The game's models can only be read on the game thread and only while
 * logged in, so requests wait in a queue and a few are drawn each game tick. Pictures that something is waiting to
 * show are drawn before those asked for ahead of time.
 */
final class PortraitService implements PortraitSource
{
	private static final Logger log = LoggerFactory.getLogger(PortraitService.class);

	/**
	 * Width and height of a portrait, in pixels. It is drawn well above the size it is shown at (a Party row is about
	 * 40 pixels, the Summary's picture several times that), and {@link CrispImages} scales it down to the exact size,
	 * so no window size stretches a small picture into blocks.
	 */
	static final int SIZE = 192;

	/**
	 * Most portraits drawn in one game tick, so a full team never stalls a frame: one portrait this size takes about
	 * 17 ms to draw, and each is drawn only once.
	 */
	static final int PER_TICK = 1;

	/** A picture someone is waiting for. */
	private static final class Request
	{
		private final String key;
		private final String speciesKey;
		private final int npcId;
		private final Consumer<BufferedImage> onReady;

		private Request(String key, String speciesKey, int npcId, Consumer<BufferedImage> onReady)
		{
			this.key = key;
			this.speciesKey = speciesKey;
			this.npcId = npcId;
			this.onReady = onReady;
		}
	}

	private final Client client;
	private final ClientThread clientThread;
	private final Function<String, Species> speciesLookup;
	private final AnimationTable animations;
	private final Map<String, BufferedImage> drawn = new ConcurrentHashMap<>();
	private final Set<String> undrawable = ConcurrentHashMap.newKeySet();
	private final Deque<Request> waiting = new ArrayDeque<>();
	private final Deque<Request> ahead = new ArrayDeque<>();

	/**
	 * Creates the service.
	 *
	 * @param client the game client
	 * @param clientThread runs work on the game thread
	 * @param speciesLookup finds a species by name or key, or returns null
	 * @param animations the standing animation of each NPC id, to pose the pictures with
	 */
	PortraitService(Client client, ClientThread clientThread, Function<String, Species> speciesLookup,
		AnimationTable animations)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.speciesLookup = speciesLookup;
		this.animations = animations;
	}

	@Override
	public void request(String speciesName, Consumer<BufferedImage> onReady)
	{
		request(speciesName, 0, onReady);
	}

	@Override
	public void request(String speciesName, int npcId, Consumer<BufferedImage> onReady)
	{
		enqueue(waiting, speciesName, npcId, onReady);
	}

	@Override
	public void requestAhead(String speciesName, int npcId, Consumer<BufferedImage> onReady)
	{
		enqueue(ahead, speciesName, npcId, onReady);
	}

	private void enqueue(Deque<Request> queue, String speciesName, int npcId, Consumer<BufferedImage> onReady)
	{
		String key = PortraitSource.cacheKey(speciesName, npcId);
		BufferedImage ready = drawn.get(key);
		if (ready != null)
		{
			onReady.accept(ready);
			return;
		}

		if (!undrawable.contains(key))
			clientThread.invokeLater(() -> queue.add(new Request(key, Species.keyFor(speciesName), npcId, onReady)));
	}

	/**
	 * Draws a few of the waiting portraits. Called once per game tick, on the game thread. A request for a picture
	 * that is already drawn is answered without using up the tick's drawing.
	 */
	void tick()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
			return;

		int left = PER_TICK;
		while (left > 0)
		{
			Request next = waiting.isEmpty() ? ahead.poll() : waiting.poll();
			if (next == null)
				return;

			if (fulfil(next))
				left--;
		}
	}

	/** Forgets every picture and every request, for when the plugin stops. */
	void clear()
	{
		drawn.clear();
		undrawable.clear();
		clientThread.invokeLater(() ->
		{
			waiting.clear();
			ahead.clear();
		});
	}

	/**
	 * Answers a request, drawing the picture first when it has not been drawn.
	 *
	 * @param request the request
	 * @return whether it had to draw
	 */
	private boolean fulfil(Request request)
	{
		BufferedImage image = drawn.get(request.key);
		boolean draws = image == null && !undrawable.contains(request.key);
		if (draws)
		{
			image = draw(speciesLookup.apply(request.speciesKey), request.npcId);
			if (image == null)
				undrawable.add(request.key);
			else
				drawn.put(request.key, image);
		}

		if (image != null)
			request.onReady.accept(image);

		return draws;
	}

	/**
	 * Draws a species from the first of its NPC ids that has a usable model, the one a creature was caught as
	 * first.
	 *
	 * @param species the species, or null
	 * @param preferred the NPC id to try first, or 0 for the species' first
	 * @return the picture, or null when none of its ids can be drawn
	 */
	private BufferedImage draw(Species species, int preferred)
	{
		if (species == null)
			return null;

		for (int npcId : tryOrder(species, preferred))
		{
			try
			{
				Model model = build(npcId);
				BufferedImage image = model == null ? null : PortraitPainter.paint(standing(model, npcId), SIZE);
				if (image != null)
					return image;
			}
			catch (RuntimeException | AssertionError e)
			{
				log.debug("Gielinor Go: could not draw NPC {}", npcId, e);
			}
		}

		return null;
	}

	/**
	 * Puts the NPC id a creature looks like first, then the rest of the species' ids in their order.
	 *
	 * @param species the species
	 * @param preferred the NPC id to try first, 0 or an id the species does not have for none
	 * @return the ids to try, in order
	 */
	static int[] tryOrder(Species species, int preferred)
	{
		int first = species.npcIdFor(preferred);
		int[] all = species.ids();
		int[] order = new int[all.length];
		int next = 0;
		if (all.length > 0)
			order[next++] = first;

		for (int id : all)
		{
			if (id != first)
				order[next++] = id;
		}

		return order;
	}

	/**
	 * Builds the lit model the game would draw for an NPC id: its parts merged, recoloured and scaled.
	 *
	 * @param npcId the NPC id
	 * @return the model, or null when the NPC has no model the client can load
	 */
	private Model build(int npcId)
	{
		NpcModels.Parts parts = NpcModels.load(client, npcId);
		return parts == null ? null : parts.scaled().light();
	}

	/**
	 * Poses a model on the first frame of its standing animation, so a still picture never shows the model's
	 * unposed shape (a T-pose for many creatures). A model without a usable standing animation stays as it is.
	 *
	 * @param model the lit model
	 * @param npcId the NPC id the model was built for
	 * @return the model's shape to draw
	 */
	private PortraitPainter.Mesh standing(Model model, int npcId)
	{
		int id = animations.idle(npcId);
		Animation animation = id == AnimationTable.NONE ? null : client.loadAnimation(id);
		if (animation == null || animation.isMayaAnim() || animation.getFrameLengths() == null
			|| animation.getFrameLengths().length == 0)
			return meshOf(model);

		AnimationController controller = new AnimationController(client, animation);
		controller.setFrame(0);
		return IdleService.copy(controller.animate(model));
	}

	private static PortraitPainter.Mesh meshOf(Model model)
	{
		int[][] corners = {model.getFaceIndices1(), model.getFaceIndices2(), model.getFaceIndices3()};
		int[][] colors = {model.getFaceColors1(), model.getFaceColors2(), model.getFaceColors3()};
		return new PortraitPainter.Mesh(model.getVerticesX(), model.getVerticesY(), model.getVerticesZ(), corners,
			colors, model.getFaceTransparencies());
	}
}
