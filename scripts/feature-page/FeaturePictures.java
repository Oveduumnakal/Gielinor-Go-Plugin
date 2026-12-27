package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.function.IntFunction;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Makes every picture and clip on the feature page out of the plugin's own drawing code. Run it with
 * {@code render.sh}.
 */
public final class FeaturePictures
{
	private static final int SCENE_W = 720;
	private static final int SCENE_H = 440;
	private static final int WINDOW_W = 880;

	/** The time from one picture to the next in the clips of a window opening, which is quick. */
	private static final long REVEAL_MS = 20;
	private static final int MARGIN = 28;
	private static final int THREADS = 4;

	/** What the window looks like behind its glass, about, where a scene is shown without one. */
	private static final Color TINT = new Color(0x33392F);

	private static final long FRAME_MS = 1000 / Clip.RATE;
	private static final int[] TREES = {1276, 1278, 1118};
	private static final int[] DEAD_TREES = {1282, 1285, 1289};

	/** One piece of the work, which may fail. */
	private interface Job
	{
		void run() throws Exception;
	}

	private final CacheModels cache;
	private final File out;
	private final AnimationTable animations = PageGame.animations();
	private final PageGame game = new PageGame();
	private final Map<String, Integer> npcs = new HashMap<>();
	private final Map<String, BufferedImage> portraits = new HashMap<>();
	private final Map<String, PortraitPainter.Mesh> shapes = new HashMap<>();
	private final Map<String, Job> jobs = new LinkedHashMap<>();
	private PanelState state;
	private BufferedImage backdrop;

	private FeaturePictures(File cacheFolder, File out) throws IOException
	{
		this.cache = new CacheModels(cacheFolder);
		this.out = out;
		JsonArray all = DataFiles.read(SpeciesTable.RESOURCE, "species",
			r -> PageGame.GSON.fromJson(r, JsonArray.class), JsonArray::new);
		for (JsonElement each : all)
		{
			JsonObject species = each.getAsJsonObject();
			JsonArray ids = species.getAsJsonArray("ids");
			String name = species.get("name").getAsString();
			npcs.put(name, ids.get(0).getAsInt());
		}
	}

	/**
	 * @param args the folder with a copy of the game's cache, the folder to write to, and the starts of the names
	 *     of the pictures to make when not all of them are wanted
	 */
	public static void main(String[] args) throws Exception
	{
		Hand.only(Hand.steady());
		FeaturePictures pictures = new FeaturePictures(new File(args[0]), new File(args[1]));
		pictures.plan();
		pictures.run(args.length > 2 ? Arrays.asList(args).subList(2, args.length) : Collections.singletonList(""));
		System.exit(0);
	}

	private void run(List<String> wanted) throws Exception
	{
		ExecutorService threads = Executors.newFixedThreadPool(THREADS);
		List<Future<?>> running = new ArrayList<>();
		for (Map.Entry<String, Job> job : jobs.entrySet())
		{
			if (wanted.stream().noneMatch(job.getKey()::startsWith))
				continue;

			running.add(threads.submit(() ->
			{
				job.getValue().run();
				return null;
			}));
		}

		for (Future<?> each : running)
			each.get();

		threads.shutdown();
	}

	private File file(String name)
	{
		File file = new File(out, name);
		file.getParentFile().mkdirs();
		return file;
	}

	private synchronized CreatureScenes.Actor actor(String species) throws IOException
	{
		int npc = npcs.get(species);
		return new CreatureScenes.Actor(cache.npc(npc), cache.motion(animations.idle(npc)),
			cache.motion(animations.walk(npc)), cache.motion(animations.attack(npc)),
			cache.motion(animations.defend(npc)));
	}

	private PortraitPainter.Mesh standing(String species) throws IOException
	{
		CreatureScenes.Actor actor = actor(species);
		float[][] posed = actor.model.posed(actor.idle, 0);
		return new PortraitPainter.Mesh(posed[0], posed[1], posed[2], actor.model.corners,
			actor.model.lit(actor.model.colors), actor.model.faded(actor.idle, 0));
	}

	private synchronized PortraitPainter.Mesh shape(String species)
	{
		return shapes.computeIfAbsent(species, name ->
		{
			try
			{
				return standing(name);
			}
			catch (IOException e)
			{
				throw new IllegalStateException(e);
			}
		});
	}

	private synchronized BufferedImage portrait(String species)
	{
		return portraits.computeIfAbsent(species, name ->
		{
			try
			{
				return PortraitPainter.paint(standing(name), 256);
			}
			catch (IOException e)
			{
				throw new IllegalStateException(e);
			}
		});
	}

	private synchronized ScenePainter scene(int width, int height, ScenePainter.Ground ground, double away,
		double raised) throws IOException
	{
		ScenePainter scene = new ScenePainter(width, height, ground, away, raised);
		int[] plants = ground == ScenePainter.Ground.GRASS ? TREES : DEAD_TREES;
		double wide = away * Math.min(1.5, (double) width / height) / 1.6;
		scene.plant(cache.object(plants[0]), -wide * 0.62, away * 0.62, 0.4);
		scene.plant(cache.object(plants[1]), wide * 0.72, away * 0.95, 1.2);
		scene.plant(cache.object(plants[2]), wide * 0.42, away * 0.45, 0);
		scene.plant(cache.object(plants[0]), wide * 0.1, away * 2.1, 2);
		scene.plant(cache.object(plants[1]), -wide * 1.1, away * 1.7, 3);
		return scene;
	}

	private void plan() throws Exception
	{
		state = game.state();
		ScenePainter ground = scene(WINDOW_W + 2 * MARGIN, WINDOW_W * 520 / 800 + 2 * MARGIN,
			ScenePainter.Ground.GRASS, 760, 60);
		ground.clear();
		backdrop = ground.picture();
		WindowStyle.share(this::wash);
		SketchBook.share(new SketchBook(Runnable::run));
		creatures();
		jars();
		badges();
		items();
		battles();
		windows();
		boxes();
		biomes();
	}

	/** What the page calls a theme in the names of its pictures. */
	private static String called(WindowTheme theme)
	{
		return theme.paper() ? "journal" : theme.glass() ? "glass" : "dark";
	}

	private void creatures()
	{
		Map<CatchOutcome, String> names = new EnumMap<>(CatchOutcome.class);
		names.put(CatchOutcome.CAUGHT, "caught");
		names.put(CatchOutcome.BROKE_FREE, "free");
		names.put(CatchOutcome.FLED, "fled");
		for (WindowTheme theme : WindowTheme.values())
		{
			String style = called(theme);
			CreatureLook look = CreatureLook.of(theme, theme.animation());
			jobs.put("scene/appear-" + style, () ->
			{
				CreatureScenes.Actor dragon = actor("Green dragon");
				try (Clip clip = new Clip(file("scene/appear-" + style + ".mp4"), SCENE_W, SCENE_H, 60))
				{
					new CreatureScenes(scene(SCENE_W, SCENE_H, ScenePainter.Ground.ASH, 900, 150), dragon, look,
						Math.toRadians(35)).appear(clip);
				}
			});
			names.forEach((outcome, name) -> jobs.put("scene/" + name + "-" + style, () -> thrown(look, outcome,
				"scene/" + name + "-" + style)));
			jobs.put("scene/hero-" + style, () ->
			{
				ScenePainter wide = scene(1280, 600, ScenePainter.Ground.GRASS, 560, 70);
				CreatureScenes scenes = new CreatureScenes(wide, actor("Unicorn"), look, Math.toRadians(50));
				try (Clip clip = new Clip(file("scene/hero-" + style + ".mp4"), 1280, 600, 100))
				{
					scenes.appear(clip, false);
					scenes.thrown(clip, JarType.RUNE, CatchOutcome.CAUGHT, 5);
				}
			});
		}
	}

	private void thrown(CreatureLook look, CatchOutcome outcome, String name) throws IOException
	{
		String species = outcome == CatchOutcome.CAUGHT ? "Goblin"
			: outcome == CatchOutcome.BROKE_FREE ? "Hellhound" : "Penguin";
		ScenePainter.Ground ground = outcome == CatchOutcome.CAUGHT ? ScenePainter.Ground.GRASS
			: outcome == CatchOutcome.BROKE_FREE ? ScenePainter.Ground.ASH : ScenePainter.Ground.SNOW;
		JarType jar = outcome == CatchOutcome.CAUGHT ? JarType.IRON
			: outcome == CatchOutcome.BROKE_FREE ? JarType.EMBER : JarType.TIDE;
		double away = outcome == CatchOutcome.FLED ? 400 : 460;
		int still = outcome == CatchOutcome.CAUGHT ? 30 : 62;
		try (Clip clip = new Clip(file(name + ".mp4"), SCENE_W, SCENE_H, still))
		{
			new CreatureScenes(scene(SCENE_W, SCENE_H, ground, away, 55), actor(species), look,
				Math.toRadians(-30)).thrown(clip, jar, outcome, 5);
		}
	}

	/** Lays small pictures out in rows on one sheet. */
	private void sheet(String name, int count, int columns, int side, IntFunction<BufferedImage> pictures)
		throws IOException
	{
		int rows = (count + columns - 1) / columns;
		BufferedImage sheet = new BufferedImage(columns * side, rows * side, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = sheet.createGraphics();
		for (int i = 0; i < count; i++)
		{
			BufferedImage picture = pictures.apply(i);
			g.drawImage(picture, i % columns * side + (side - picture.getWidth()) / 2,
				i / columns * side + (side - picture.getHeight()) / 2, null);
		}

		g.dispose();
		Clip.still(sheet, file(name), 90);
	}

	private void jars()
	{
		JarType[] all = JarType.values();
		for (JarType jar : all)
		{
			String name = "jar/" + jar.name().toLowerCase();
			jobs.put(name, () ->
			{
				try (Clip clip = new Clip(file(name + ".mp4"), JarScenes.side(), JarScenes.side(), 22))
				{
					JarScenes.burst(clip, jar, 7);
				}
			});
		}
	}

	private void badges()
	{
		List<String> towns = new ArrayList<>();
		JsonArray leagues = DataFiles.read(LeagueTable.RESOURCE, "leagues",
			r -> PageGame.GSON.fromJson(r, JsonArray.class), JsonArray::new);
		for (JsonElement league : leagues)
			league.getAsJsonObject().getAsJsonArray("towns").forEach(town -> towns.add(town.getAsString()));

		for (BattleBlock.Sigil look : new BattleBlock.Sigil[] {BattleBlock.Sigil.LOCKED, BattleBlock.Sigil.NORMAL,
			BattleBlock.Sigil.GOLD})
		{
			String name = "badge/" + look.name().toLowerCase() + ".webp";
			jobs.put(name, () -> sheet(name, towns.size(), 8, 128,
				i -> BadgeIcons.source(towns.get(i), look, 128)));
		}
	}

	private void items()
	{
		jobs.put("item/healing", () -> sheet("item/healing.webp", ItemType.values().length, 4, 128,
			i -> ItemIcons.source(ItemType.values()[i], 128)));
		jobs.put("item/held", () -> sheet("item/held.webp", HeldItem.values().length, 7, 128,
			i -> HeldIcons.source(HeldItem.values()[i], 128)));
	}

	private void battles()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (String kind : new String[] {"automatic", "turns"})
			{
				String name = "battle/" + kind + "-" + called(theme);
				jobs.put(name, () -> demo(name, WindowStyle.of(theme, theme.animation(), 1), kind.equals("turns")));
			}

			jobs.put("battle/chart-" + called(theme), () -> chart(theme));
		}

		Map<ProjectileLook, String> casters = new EnumMap<>(ProjectileLook.class);
		for (ProjectileLook look : ProjectileLook.values())
			casters.put(look, "Dark wizard");

		casters.put(ProjectileLook.ARROW, "Gnome Archer");
		casters.put(ProjectileLook.FIRE, "Green dragon");
		casters.put(ProjectileLook.ICE, "Skeletal Wyvern");
		casters.forEach((look, species) -> jobs.put("shot/" + look.name().toLowerCase(), () -> shot(look, species)));
	}

	private void demo(String name, WindowStyle style, boolean turns) throws IOException
	{
		double scale = 2;
		int width = turns ? BattleDemoPainter.TURN_MIN_W : BattleDemoPainter.SCENE_W;
		PortraitCache pictures = new PortraitCache((species, ready) -> ready.accept(portrait(species)), () -> 0L);
		pictures.image("Imp", 0);
		pictures.image("Chicken", 0);
		try (Clip clip = new Clip(file(name + ".mp4"), (int) (width * scale), (int) (BattleDemoPainter.WORLD_H * scale),
			95))
		{
			for (long t = 0; t < BattleDemo.LOOP_MS; t += FRAME_MS)
			{
				BufferedImage picture = new BufferedImage((int) (width * scale),
					(int) (BattleDemoPainter.WORLD_H * scale), BufferedImage.TYPE_INT_RGB);
				Graphics2D g = picture.createGraphics();
				WindowStyle.prepare(g);
				g.scale(scale, scale);
				BattleDemoPainter.paintWorld(g, style, MotionMode.FULL, t, turns, BattleDemo.at(turns, t), null,
					pictures, width);
				g.dispose();
				clip.add(picture);
			}
		}
	}

	private void chart(WindowTheme theme) throws IOException
	{
		int side = 560;
		WindowStyle style = WindowStyle.of(theme, 1.6);
		try (Clip clip = new Clip(file("battle/chart-" + called(theme) + ".mp4"), side, side, 22))
		{
			for (long t = 0; t < StyleChart.TURN_MS * CombatType.values().length; t += FRAME_MS)
			{
				BufferedImage picture = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = picture.createGraphics();
				WindowStyle.prepare(g);
				g.setColor(style.color(ThemeColor.WINDOW));
				g.fillRect(0, 0, side, side);
				StyleChart.draw(g, style, new Rectangle(24, 20, side - 48, side - 40),
					new PageText(style, PageText.Sink.NONE), t, MotionMode.FULL);
				g.dispose();
				clip.add(picture);
			}
		}
	}

	/** Has a creature fire one of the things a move can throw at another. */
	private void shot(ProjectileLook look, String species) throws IOException
	{
		int width = 480;
		int height = 270;
		CreatureScenes.Actor caster = actor(species);
		CreatureScenes.Actor target = actor("Goblin");
		boolean breath = look == ProjectileLook.FIRE || look == ProjectileLook.ICE;
		SceneModel flying;
		CacheModels.Motion spin;
		CacheModels.Motion strike;
		synchronized (this)
		{
			flying = cache.projectile(look);
			spin = cache.motion(look.animationId());
			strike = breath ? cache.motion(animations.secondAttack(npcs.get(species))) : caster.attack;
		}

		boolean large = caster.model.tiles > 1;
		boolean flies = look == ProjectileLook.ICE;
		double gap = flies ? 290 : large ? 300 : 150;
		ScenePainter scene = scene(width, height, flies ? ScenePainter.Ground.ASH
			: ScenePainter.Ground.GRASS, flies ? 860 : large ? 900 : 470, flies ? 190 : large ? 190 : 90);
		double aim = Math.atan2(-1, 0);
		double from = Math.min(caster.model.height() * 0.6, 150);
		double lead = flies ? 230 : 0;
		double lift = flies ? 70 : 0;
		ProjectilePath path = new ProjectilePath(breath ? -gap : -gap + 30, 0, from - lift, gap - lead, 0,
			target.model.height() * 0.6 - lift);
		short[] own = flying.colors;
		try (Clip clip = new Clip(file("shot/" + look.name().toLowerCase() + ".mp4"), width, height, 16))
		{
			for (int tick = -10; tick < 80; tick += 2)
			{
				scene.clear();
				boolean strikes = tick >= 0 && strike != null && tick < strike.ticks();
				boolean hurt = tick >= TurnMotion.IMPACT_TICK && target.defend != null
					&& tick - TurnMotion.IMPACT_TICK < target.defend.ticks();
				stand(scene, caster, strikes ? strike : caster.idle, strikes ? tick : tick + 10, -gap, aim);
				stand(scene, target, hurt ? target.defend : target.idle,
					hurt ? tick - TurnMotion.IMPACT_TICK : tick + 10, gap, -aim);
				if (ProjectilePath.visible(tick))
					scene.add(flying, sized(flying.posed(spin, tick), look.size() / 128.0), flying.lit(own),
						flying.faded(spin, tick), new double[] {path.x(tick), path.y(tick), -path.height(tick)}, aim);

				clip.add(scene.picture());
			}
		}
	}

	private static void stand(ScenePainter scene, CreatureScenes.Actor actor, CacheModels.Motion motion, int tick,
		double east, double turn)
	{
		scene.add(actor.model, actor.model.posed(motion, tick), actor.model.lit(actor.model.colors),
			actor.model.faded(motion, tick), new double[] {east, 0, 0}, turn);
	}

	private static float[][] sized(float[][] vertices, double size)
	{
		float[][] small = new float[3][vertices[0].length];
		for (int axis = 0; axis < 3; axis++)
		{
			for (int v = 0; v < small[axis].length; v++)
				small[axis][v] = (float) (vertices[axis][v] * size);
		}

		return small;
	}

	/** Gives glass a blurred picture of what is behind it, as the plugin takes from the game's own frames. */
	private BufferedImage wash(String surface, Rectangle box)
	{
		int across = 14;
		int down = 9;
		if (backdrop == null || box.width < across || box.height < down)
			return null;

		BufferedImage wash = new BufferedImage(across, down, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < down; y++)
		{
			for (int x = 0; x < across; x++)
			{
				long[] sum = new long[3];
				int count = 0;
				for (int v = box.y + y * box.height / down; v < box.y + (y + 1) * box.height / down; v += 2)
				{
					for (int u = box.x + x * box.width / across; u < box.x + (x + 1) * box.width / across; u += 2)
					{
						int rgb = backdrop.getRGB(Math.max(0, Math.min(backdrop.getWidth() - 1, u)),
							Math.max(0, Math.min(backdrop.getHeight() - 1, v)));
						for (int i = 0; i < 3; i++)
							sum[i] += rgb >> (16 - 8 * i) & 255;

						count++;
					}
				}

				wash.setRGB(x, y, count == 0 ? 0 : (int) (sum[0] / count) << 16 | (int) (sum[1] / count) << 8
					| (int) (sum[2] / count));
			}
		}

		return wash;
	}

	private BufferedImage framed(PageWindow window)
	{
		BufferedImage picture = new BufferedImage(backdrop.getWidth(), backdrop.getHeight(),
			BufferedImage.TYPE_INT_RGB);
		Graphics2D g = picture.createGraphics();
		g.drawImage(backdrop, 0, 0, null);
		g.translate(MARGIN, MARGIN);
		window.paint(g);
		g.dispose();
		return picture;
	}

	private PageWindow window(WindowTheme theme, MotionMode motion)
	{
		PageWindow window = new PageWindow(theme, motion, WINDOW_W, this::portrait, this::shape);
		window.publish(state);
		return window;
	}

	private void windows()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			for (String page : new String[] {"party", "summary", "bag", "storage", "collection", "tasks", "battle"})
				jobs.put("window/" + page + "-" + called(theme), () -> page(theme, page));

			jobs.put("window/tour-" + called(theme), () -> tour(theme));
		}

		jobs.put("window/starter-glass", () ->
		{
			PageWindow window = window(WindowTheme.RUNELITE_GLASS, MotionMode.OFF);
			window.introAtStarter(PageGame.newPlayer(), WindowLook.GLASS_SILVER, 2);
			Clip.still(framed(window), file("window/starter-glass.webp"), 84);
		});

		for (ShardPattern pattern : ShardPattern.values())
			reveal("pattern-" + pattern.name().toLowerCase().replace('_', '-'), pattern, null);

		for (SketchOrder order : SketchOrder.values())
			reveal("order-" + order.name().toLowerCase(), null, new SketchMix(order, SketchFill.SPREAD, 3));

		for (SketchFill fill : SketchFill.values())
			reveal("fill-" + fill.name().toLowerCase(), null, new SketchMix(SketchOrder.OUTWARD, fill, 3));
	}

	private void page(WindowTheme theme, String page) throws IOException
	{
		PageWindow window = window(theme, MotionMode.OFF);
		window.openAtOnce();
		if (page.equals("summary"))
			window.click(WindowPages.rowId(0));
		else if (!page.equals("party"))
			window.click(WindowTab.valueOf(page.toUpperCase()).hitId());

		window.settle();
		Clip.still(framed(window), file("window/" + page + "-" + called(theme) + ".webp"), 84);
	}

	/** Opens the window, goes round some of its pages and closes it again. */
	private void tour(WindowTheme theme) throws IOException
	{
		PageWindow window = window(theme, MotionMode.FULL);
		String[] stops = {WindowTab.BAG.hitId(), WindowTab.BATTLE.hitId(), WindowTab.PARTY.hitId()};
		int start = 10;
		int stay = 48;
		int close = start + stay * (stops.length + 1);
		try (Clip clip = new Clip(file("window/tour-" + called(theme) + ".mp4"),
			backdrop.getWidth(), backdrop.getHeight(), 52))
		{
			for (int frame = 0; frame < close + 34; frame++, window.now += FRAME_MS)
			{
				if (frame == start)
				{
					window.shell.open(window.now);
					window.shell.focusLost(window.now);
				}

				int stop = (frame - start) / stay - 1;
				if (frame > start && (frame - start) % stay == 0 && stop >= 0 && stop < stops.length)
					window.click(stops[stop]);

				if (frame == close)
					window.shell.close(window.now, ShellMotion.Phase.CLOSE);

				clip.add(framed(window));
			}
		}
	}

	/** Builds a small window up in one particular way, holds it and takes it apart again. */
	private void reveal(String name, ShardPattern pattern, SketchMix mix)
	{
		jobs.put("window/" + name, () ->
		{
			int width = 400;
			int height = 260;
			ShardPicker picker = new ShardPicker(new Random(3));
			picker.only(pattern);
			picker.only(mix);
			UiReveal reveal = new UiReveal(picker);
			reveal.renew();
			WindowStyle style = mix != null
				? WindowStyle.of(WindowTheme.FIELD_JOURNAL, WindowAnimation.SKETCH, 1).drawnBy(reveal.hand())
				: WindowStyle.of(WindowTheme.RUNELITE_GLASS, WindowAnimation.SHARD, 1);
			Rectangle box = new Rectangle(30, 24, width - 60, height - 48);
			Rectangle area = new Rectangle(box.x - 10, box.y - 10, box.width + 20, box.height + 20);
			Point2D corner = new Point2D.Double(box.x, box.getMaxY());
			Image behind = backdrop.getScaledInstance(width, -1, Image.SCALE_AREA_AVERAGING);
			long build = style.animation().slowestMs();
			long hold = 1200;
			long closes = build + hold;
			double shown = mix == null ? 0.60 : name.startsWith("order") ? 0.38 : 0.82;
			int still = 0;
			while (built(still * REVEAL_MS, closes, build) < shown)
				still++;

			try (Clip clip = new Clip(file("window/" + name + ".mp4"), width, height, still + 4,
				(int) (1000 / REVEAL_MS)))
			{
				for (long ms = -4 * REVEAL_MS; ms < closes + build + 200; ms += REVEAL_MS)
				{
					double done = built(ms, closes, build);
					BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
					Graphics2D g = picture.createGraphics();
					WindowStyle.prepare(g);
					g.drawImage(behind, 0, 0, null);
					if (done > 0)
						reveal.paint(g, style, area, corner, Math.min(1, done),
							(layer, drawn) -> small(layer, drawn, box));

					g.dispose();
					clip.add(picture);
				}
			}
		});
	}

	/** Gives how far the main window is built at a time, opening at 0 and closing later, as it does in the game. */
	private static double built(long ms, long closes, long buildMs)
	{
		if (ms < 0)
			return 0;

		return ms < closes ? ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.OPEN, ms, buildMs).built
			: ShellMotion.built(MotionMode.FULL, ShellMotion.Phase.CLOSE, ms - closes, buildMs).built;
	}

	/** Paints a small stand-in for the window, with three creatures in it. */
	private void small(Graphics2D g, WindowStyle style, Rectangle box)
	{
		WindowStyle.prepare(g);
		style.windowStill(g, box, false);
		int pad = style.metrics().pad;
		int head = style.px(30);
		Shape clip = g.getClip();
		g.clip(style.outline(WindowStyle.Kind.FRAME, box));
		style.header(g, new Rectangle(box.x, box.y, box.width, head));
		g.setClip(clip);
		style.rim(g, box);
		style.tab(g, new Rectangle(box.x + pad, box.y + 4, style.px(74), head - 8), "Party", true, false, 0);
		style.closeButton(g, new Rectangle(box.x + box.width - pad - 32, box.y + 4, 32, head - 8), 0, 0);
		String[] names = {"Unicorn", "Imp", "Goblin"};
		int top = box.y + head + 6;
		int height = (box.height - head - 20) / names.length;
		for (int i = 0; i < names.length; i++)
		{
			Rectangle row = new Rectangle(box.x + pad, top + i * (height + 4), box.width - 2 * pad, height);
			style.plate(g, row, i == 0, 0, 0);
			if (!style.hand().inkOnly)
				g.drawImage(portrait(names[i]), row.x + 14, row.y + 3, height - 6, height - 6, null);

			style.text(g, names[i], row.x + height + 18, row.y + height / 2 + 5,
				style.font(WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS), WindowStyle.rowText(i == 0));
			style.hpBar(g, new Rectangle(row.x + row.width - 120, row.y + height / 2 - 4, 96, 8), 1 - i * 0.32);
		}
	}

	/** Paints one of the small boxes on a piece of the game, twice as large as it is by default. */
	private void box(String name, Dimension size, Consumer<Graphics2D> painter) throws IOException
	{
		int pad = 24;
		BufferedImage picture = new BufferedImage(size.width + 2 * pad, size.height + 2 * pad,
			BufferedImage.TYPE_INT_RGB);
		Graphics2D g = picture.createGraphics();
		WindowStyle.prepare(g);
		int side = Math.max(picture.getWidth(), picture.getHeight() * backdrop.getWidth() / backdrop.getHeight());
		g.drawImage(backdrop.getScaledInstance(side, -1, Image.SCALE_AREA_AVERAGING), 0, 0, null);
		g.translate(pad, pad);
		painter.accept(g);
		g.dispose();
		Clip.still(picture, file(name), 88);
	}

	private void boxes()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			boxes(WindowStyle.of(theme, 1.6), "-" + called(theme) + ".webp");
			jobs.put("box/bubbles-" + called(theme), () -> bubbles(theme));
		}
	}

	private void boxes(WindowStyle style, String end)
	{
		PortraitCache pictures = new PortraitCache((species, ready) -> ready.accept(portrait(species)), () -> 0L);
		jobs.put("box/party" + end, () ->
		{
			List<RowModel> rows = PartyBoxModel.rows(state.team());
			rows.forEach(row -> pictures.image(row.species(), row.view().npcId()));
			box("box/party" + end, PartyBoxPainter.size(style, rows.size()),
				g -> new PartyBoxPainter(pictures, PageText.Sink.NONE).paint(g, style, rows, 10_000L));
		});
		jobs.put("box/tracker" + end, () ->
		{
			List<TrackerView.Line> lines = Arrays.asList(
				new TrackerView.Line(TrackerView.Kind.TASK, "task:0", "Catch 3 creatures",
					"1 / 3", 1 / 3.0, null, false),
				new TrackerView.Line(TrackerView.Kind.TASK, "task:3", "Weekly: win 10 battles", "Done!", 1, null, true),
				new TrackerView.Line(TrackerView.Kind.EGG, "egg:0", "Rare egg", "838 steps", 0.65, Rarity.RARE, false));
			box("box/tracker" + end, TrackerPainter.size(style, lines.size()),
				g -> new TrackerPainter(PageText.Sink.NONE).paint(g, style, lines));
		});
		for (String open : new String[] {"", "attack"})
		{
			String name = "box/controls" + (open.isEmpty() ? "" : "-" + open) + end;
			jobs.put(name, () -> controls(name, open, style));
		}
	}

	private void controls(String name, String open, WindowStyle style) throws IOException
	{
		MoveTable moves = DataFiles.read(MoveTable.RESOURCE, "moves", r -> MoveTable.load(PageGame.GSON, r),
			MoveTable::empty);
		Combatant mine = new Combatant(game.species.find("Green dragon"), "Ember", 34, 0.72)
			.moves(Arrays.asList(moves.find("dragon_claw"), moves.find("dragonfire"), moves.find("intimidate"),
				moves.find("scorch")));
		Combatant foe = new Combatant(game.species.find("Hill Giant"), "Hill Giant", 28, 0.41);
		List<BattleView.Option> team = Arrays.asList(new BattleView.Option(1, "Lesser demon", 28, 0.82),
			new BattleView.Option(2, "Rattle", 41, 0.35));
		BattleView view = new BattleView(mine, foe, false, true, JarType.GIANT, 4, 10, 0.7, team,
			Collections.singletonList(new BattleView.ItemOption(ItemType.SMALL_SALVE, 3, team)));
		BattleControlsModel model = new BattleControlsModel(choice ->
		{
		});
		model.show(view, new BattleControlsModel.Keys("F1", "F2", "F3", "F5", "F4"));
		BattleControlsModel.Layout layout = model.layout(style);
		if (!open.isEmpty())
		{
			Rectangle at = model.hits().stream().filter(hit -> hit.id().equals(open)).findFirst().get().bounds();
			model.onPressed(at.x + 2, at.y + 2, 1);
			model.onReleased(at.x + 2, at.y + 2, 1);
			layout = model.layout(style);
		}

		BattleControlsModel.Layout shown = layout;
		box(name, shown.size, g -> new BattleControlsPainter(PageText.Sink.NONE).paint(g, style, model, shown));
	}

	/** Moves the pointer onto a wild creature, over its jar bubble and over its info bubble. */
	private void bubbles(WindowTheme theme) throws IOException
	{
		int width = 640;
		int height = 440;
		double scale = 1.5;
		Species species = game.species.find("Goblin");
		CreatureScenes.Actor actor = actor("Goblin");
		ScenePainter scene = scene(width, height, ScenePainter.Ground.GRASS, 560, 20);
		WindowStyle style = WindowStyle.of(theme, theme.animation(), 1);
		WildEntry entry = new WildEntry(7, species, 5, species.level(), false, false);
		entry.record(WildRecord.of(2, false));
		List<JarSuggest.JarChoice> jars = Arrays.asList(new JarSuggest.JarChoice(JarType.BRONZE, 31, 0.52, false),
			new JarSuggest.JarChoice(JarType.IRON, 14, 0.71, false),
			new JarSuggest.JarChoice(JarType.RUNE, 6, 0.86, false),
			new JarSuggest.JarChoice(JarType.STAB, 3, 0.94, false));
		BubbleOffer offer = new BubbleOffer(7, JarType.BRONZE, jars, true, false,
			WildCardContent.of(entry, jars.get(0), false));
		double[] feet = scene.camera.canvas(0, 0, -actor.model.height() * 0.5);
		double[] head = scene.camera.canvas(0, 0, -actor.model.height() - 12);
		BubbleAnchors anchors = new BubbleAnchors(feet[0] / scale, feet[1] / scale, head[0] / scale, head[1] / scale);
		Rectangle view = new Rectangle(0, 0, (int) (width / scale), (int) (height / scale));
		WildBubbles bubbles = new WildBubbles();
		BubblePainter painter = new BubblePainter();
		double[] pointer = {20, view.height - 20};
		String name = "box/bubbles-" + called(theme) + ".mp4";
		try (Clip clip = new Clip(file(name), width, height, 150))
		{
			for (int frame = 0; frame < 230; frame++)
			{
				long now = 100_000 + frame * FRAME_MS;
				double[] goal = {20, view.height - 20};
				BubbleFrame current = bubbles.frame(id -> anchors, view, new Dimension(210, 190), now, MotionMode.FULL);
				if (frame >= 10 && frame < 45)
					goal = new double[] {anchors.originX(), anchors.originY()};
				else if (frame >= 45 && frame < 190)
					goal = over(current, frame < 105 ? BubbleKind.JAR : BubbleKind.INFO, pointer);

				for (int i = 0; i < 2; i++)
					pointer[i] += (goal[i] - pointer[i]) * 0.22;

				boolean near = Math.hypot(pointer[0] - anchors.originX(), pointer[1] - anchors.originY()) < 40;
				bubbles.tick(offer, anchors, view, near, Collections.emptyList(), (int) pointer[0], (int) pointer[1],
					now, MotionMode.FULL);
				scene.clear();
				stand(scene, actor, actor.idle, frame * 2, 0, Math.toRadians(-20));
				BufferedImage picture = scene.picture();
				Graphics2D g = picture.createGraphics();
				WindowStyle.prepare(g);
				g.scale(scale, scale);
				WildCardContent card = offer.card();
				Dimension size = painter.cardSize(g, card, style);
				painter.paint(g, bubbles.frame(id -> anchors, view, size, now, MotionMode.FULL), style, now);
				cursor(g, pointer[0], pointer[1]);
				g.dispose();
				clip.add(picture);
			}
		}
	}

	private static double[] over(BubbleFrame frame, BubbleKind kind, double[] none)
	{
		for (BubbleFrame.Disc disc : frame.discs())
		{
			if (disc.kind() == kind)
				return new double[] {disc.x(), disc.y()};
		}

		return none.clone();
	}

	private static void cursor(Graphics2D g, double x, double y)
	{
		Path2D arrow = new Path2D.Double();
		double[][] corners = {{0, 0}, {0, 15}, {3.6, 11.6}, {6.2, 17.2}, {8.6, 16.1}, {6.1, 10.7}, {11, 10.6}};
		for (double[] corner : corners)
		{
			if (corner == corners[0])
				arrow.moveTo(x, y);
			else
				arrow.lineTo(x + corner[0], y + corner[1]);
		}

		arrow.closePath();
		g.setColor(Color.WHITE);
		g.fill(arrow);
		g.setColor(Color.BLACK);
		g.draw(arrow);
	}

	private void biomes()
	{
		String[] all = {"grassland-farmland", "forest-woodland", "town-castle", "coast-sea", "swamp-jungle", "desert",
			"snow-mountain", "volcano-fire", "cave-dungeon", "crypt-haunted", "wilderness", "otherworldly"};
		for (String biome : all)
		{
			jobs.put("biome/" + biome + "-drawn", () -> drawn(biome));
			jobs.put("biome/" + biome + "-glass", () -> biome(biome, true));
			jobs.put("biome/" + biome + "-plain", () -> biome(biome, false));
		}
	}

	/** Plays a biome's loop once, as it is or behind glass; the sunlight crosses once in that time, so it loops. */
	private void biome(String biome, boolean behindGlass) throws IOException
	{
		BiomeLoop loop = BiomeLoop.load(PageGame.GSON, biome);
		BufferedImage first = loop.decode(0);
		int width = first.getWidth() / 2 * 2;
		int height = first.getHeight() / 2 * 2;
		long round = 0;
		while (loop.frameAt(round) < loop.frames() - 1 && round < 20_000)
			round += FRAME_MS;

		StainedGlass glass = behindGlass ? StainedGlass.load(biome, width, height) : null;
		try (Clip clip = new Clip(file("biome/" + biome + (behindGlass ? "-glass" : "-plain") + ".mp4"), width, height,
			0))
		{
			for (long t = 0; t <= round; t += FRAME_MS)
			{
				BufferedImage picture = loop.decode(loop.frameAt(t));
				if (glass != null)
				{
					BufferedImage pane = glass.show(picture, t * StainedGlass.SUN_MS / (round + FRAME_MS), null);
					picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
					Graphics2D g = picture.createGraphics();
					g.setColor(TINT);
					g.fillRect(0, 0, width, height);
					g.drawImage(pane, 0, 0, null);
					g.dispose();
				}

				clip.add(picture);
			}
		}
	}

	/** The Field journal shows a biome as a flip-book in pencil. Plays it once. */
	private void drawn(String biome) throws IOException
	{
		BiomeLoop loop = BiomeLoop.load(PageGame.GSON, biome);
		BufferedImage first = loop.still();
		int width = first.getWidth() / 2 * 2;
		int height = first.getHeight() / 2 * 2;
		FlipBook book = new FlipBook(loop, width, height, PencilBox.SEED);
		while (!book.done())
			book.drawNext();

		try (Clip clip = new Clip(file("biome/" + biome + "-drawn.mp4"), width, height, 0))
		{
			for (long t = 0; t < Math.round(loop.frames() * 1000 / loop.fps()); t += FRAME_MS)
				clip.add(book.page(book.pageAt(t), null));
		}
	}
}
