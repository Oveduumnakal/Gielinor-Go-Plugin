/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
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

	/** Pictures a second in a build-up, which the glow's own fading smooths between. */
	static final int BUILD_FRAMES_PER_SECOND = 16;

	/** The most pictures in a build-up, so a long one keeps its memory small. */
	static final int MOST_BUILD_FRAMES = 32;

	/** A build-up someone is waiting for. */
	private static final class BuildRequest
	{
		private final String speciesKey;
		private final int npcId;
		private final Consumer<IdleStrip> onReady;

		private BuildRequest(String speciesKey, int npcId, Consumer<IdleStrip> onReady)
		{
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
	private final ShapeShelf shapes = new ShapeShelf();
	private final Set<String> undrawable = ConcurrentHashMap.newKeySet();
	private final ModelPatience patience = new ModelPatience();
	private final List<Request> again = new ArrayList<>();
	private final Deque<Request> waiting = new ArrayDeque<>();
	private final Deque<Request> ahead = new ArrayDeque<>();
	private final Deque<BuildRequest> builds = new ArrayDeque<>();
	private final Deque<Request> shapeless = new ArrayDeque<>();
	private volatile Executor painting;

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

	@Override
	public void requestBuild(String speciesName, int npcId, Consumer<IdleStrip> onReady)
	{
		if (painting != null)
			clientThread.invokeLater(() -> builds.add(new BuildRequest(Species.keyFor(speciesName), npcId, onReady)));
	}

	@Override
	public PortraitPainter.Mesh shape(String speciesName, int npcId)
	{
		String key = PortraitSource.cacheKey(speciesName, npcId);
		PortraitPainter.Mesh shape = shapes.get(key);
		if (shape == null && drawn.containsKey(key) && shapes.miss(key))
			clientThread.invokeLater(() -> shapeless.add(new Request(key, Species.keyFor(speciesName), npcId, null)));

		return shape;
	}

	/**
	 * Lets the service draw build-ups, which are too many pictures to draw on the game thread.
	 *
	 * @param painting paints them, off the game thread; null for no build-ups
	 */
	void paintBuildsWith(Executor painting)
	{
		this.painting = painting;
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
	 * that is already drawn is answered without using up the tick's drawing. One build-up's shape is taken as well;
	 * that is quick, and its pictures are painted off the game thread. So is one shape that was let go and is wanted
	 * again.
	 */
	void tick()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
			return;

		if (!builds.isEmpty())
			build(builds.poll());

		Request shapeOnly = shapeless.poll();
		if (shapeOnly != null)
			takeShape(speciesLookup.apply(shapeOnly.speciesKey), shapeOnly);

		int left = PER_TICK;
		while (left > 0)
		{
			Request next = waiting.isEmpty() ? ahead.poll() : waiting.poll();
			if (next == null)
				break;

			if (fulfil(next))
				left--;
		}

		ahead.addAll(again);
		again.clear();
	}

	/** Forgets every picture and every request, for when the plugin stops. */
	void clear()
	{
		drawn.clear();
		shapes.clear();
		undrawable.clear();
		patience.clear();
		clientThread.invokeLater(() ->
		{
			waiting.clear();
			ahead.clear();
			builds.clear();
			shapeless.clear();
			again.clear();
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
			Species species = speciesLookup.apply(request.speciesKey);
			image = draw(species, request);
			if (image != null)
			{
				patience.found(request.key);
				drawn.put(request.key, image);
			}
			else if (species == null || patience.over(request.key, client.getTickCount()))
			{
				undrawable.add(request.key);
			}
			else
			{
				again.add(request);
			}
		}

		if (image != null)
			request.onReady.accept(image);

		return draws;
	}

	/**
	 * Draws a species from the first of its NPC ids that has a usable model, the one a creature was caught as
	 * first, and keeps the shape it was drawn from.
	 *
	 * @param species the species, or null
	 * @param request what is wanted, with the NPC id to try first, or 0 for the species' first
	 * @return the picture, or null when none of its ids can be drawn
	 */
	private BufferedImage draw(Species species, Request request)
	{
		if (species == null)
			return null;

		for (int npcId : tryOrder(species, request.npcId))
		{
			try
			{
				Model model = build(npcId);
				PortraitPainter.Mesh shape = model == null ? null : standing(model, npcId);
				BufferedImage image = shape == null ? null : PortraitPainter.paint(shape, SIZE);
				if (image == null)
					continue;

				shapes.put(request.key, shape);
				return image;
			}
			catch (RuntimeException | AssertionError e)
			{
				log.debug("Gielinor Go: could not draw NPC {}", npcId, e);
			}
		}

		return null;
	}

	/** Takes the shape of a creature again whose picture is there already, from the same NPC id. */
	private void takeShape(Species species, Request request)
	{
		for (int npcId : species == null ? new int[0] : tryOrder(species, request.npcId))
		{
			try
			{
				Model model = build(npcId);
				if (model == null)
					continue;

				shapes.put(request.key, standing(model, npcId));
				return;
			}
			catch (RuntimeException | AssertionError e)
			{
				log.debug("Gielinor Go: could not take the shape of NPC {}", npcId, e);
			}
		}

		shapes.unanswered(request.key);
	}

	/**
	 * Takes a creature's standing shape on the game thread and has its build-up painted off it. A species with no
	 * model to draw never answers.
	 *
	 * @param request the request
	 */
	private void build(BuildRequest request)
	{
		Executor painter = painting;
		Species species = speciesLookup.apply(request.speciesKey);
		if (painter == null || species == null)
			return;

		for (int npcId : tryOrder(species, request.npcId))
		{
			try
			{
				NpcModels.Parts parts = NpcModels.load(client, npcId);
				if (parts == null)
					continue;

				int tiles = parts.size();
				PortraitPainter.Mesh mesh = standing(parts.scaled().light(), npcId);
				painter.execute(() -> paintBuild(mesh, tiles, request.onReady));
				return;
			}
			catch (RuntimeException | AssertionError e)
			{
				log.debug("Gielinor Go: could not take the shape of NPC {}", npcId, e);
			}
		}
	}

	private static void paintBuild(PortraitPainter.Mesh mesh, int tiles, Consumer<IdleStrip> onReady)
	{
		try
		{
			double seconds = ModelAssembly.seconds(tiles);
			int frames = buildFrames(seconds);
			double[] progress = new double[frames];
			long[] millis = new long[frames];
			for (int i = 0; i < frames; i++)
			{
				progress[i] = (i + 1.0) / frames;
				millis[i] = Math.round(seconds * 1000.0 * (i + 1) / frames) - Math.round(seconds * 1000.0 * i / frames);
			}

			List<BufferedImage> pictures = PortraitPainter.paintAssembly(mesh, progress, SIZE);
			if (pictures != null)
				onReady.accept(new IdleStrip(pictures, millis));
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: could not paint a build-up", e);
		}
	}

	/**
	 * Gives how many pictures a build-up has.
	 *
	 * @param seconds how long it lasts
	 * @return {@link #BUILD_FRAMES_PER_SECOND} for each second, at least 2 and at most {@link #MOST_BUILD_FRAMES}
	 */
	static int buildFrames(double seconds)
	{
		return (int) Math.max(2, Math.min(MOST_BUILD_FRAMES, Math.round(seconds * BUILD_FRAMES_PER_SECOND)));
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
	 * @return a copy of the model's shape, which can be painted off the game thread
	 */
	private PortraitPainter.Mesh standing(Model model, int npcId)
	{
		Model posed = posed(model, npcId);
		return IdleService.copy(posed == null ? model : posed);
	}

	/**
	 * Poses a model on the first frame of its standing animation.
	 *
	 * @param model the lit model
	 * @param npcId the NPC id the model was built for
	 * @return the posed model, or null when the NPC has no usable standing animation
	 */
	private Model posed(Model model, int npcId)
	{
		int id = animations.idle(npcId);
		Animation animation = id == AnimationTable.NONE ? null : client.loadAnimation(id);
		if (animation == null || animation.isMayaAnim() || animation.getFrameLengths() == null
			|| animation.getFrameLengths().length == 0)
			return null;

		AnimationController controller = new AnimationController(client, animation);
		controller.setFrame(0);
		return controller.animate(model);
	}
}
