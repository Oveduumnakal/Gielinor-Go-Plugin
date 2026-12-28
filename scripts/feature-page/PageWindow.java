package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Proxy;
import java.util.function.Consumer;
import java.util.function.Function;

/** The plugin's real window with its real pages, painted onto a picture and clicked from code. */
final class PageWindow
{
	final WindowShell shell;
	final PortraitCache pictures;
	private final WindowPages pages;
	final int width;
	final int height;
	long now = 1_000_000L;

	/**
	 * @param theme the theme
	 * @param motion whether things move
	 * @param width the window's width
	 * @param portraits gives the picture of a creature by its name
	 * @param shapes gives the shape it was painted from
	 */
	PageWindow(WindowTheme theme, MotionMode motion, int width, Function<String, BufferedImage> portraits,
		Function<String, PortraitPainter.Mesh> shapes)
	{
		this.width = width;
		this.height = (int) Math.round(width * 520.0 / 800);
		shell = new WindowShell(new WindowShell.Host()
		{
			@Override
			public WindowTheme theme()
			{
				return theme;
			}

			@Override
			public MotionMode motion()
			{
				return motion;
			}

			@Override
			public boolean keyboard()
			{
				return true;
			}

			@Override
			public void resetWindow()
			{
				return;
			}

			@Override
			public void resizeWindow(int wanted)
			{
				return;
			}

			@Override
			public void notice(NoticeMessage message)
			{
				return;
			}

			@Override
			public Point2D opener()
			{
				return new Point2D.Double(width * 0.06, height * 1.02);
			}
		});
		pictures = new PortraitCache(new PortraitSource()
		{
			@Override
			public void request(String name, Consumer<BufferedImage> ready)
			{
				ready.accept(portraits.apply(name));
			}

			@Override
			public PortraitPainter.Mesh shape(String name, int npcId)
			{
				return shapes.apply(name);
			}
		}, () -> now);
		PanelActions none = (PanelActions) Proxy.newProxyInstance(PanelActions.class.getClassLoader(),
			new Class<?>[] {PanelActions.class}, (proxy, method, args) -> null);
		pages = new WindowPages(shell, none, pictures, () -> now, PageText.Sink.NONE);
		BiomeTable biomes = BiomeTable.bundled(PageGame.GSON);
		PencilBox pencils = new PencilBox(Runnable::run, Runnable::run,
			biome -> BiomeLoop.load(PageGame.GSON, biome));
		pages.scenery(new SummaryScene(biomes, BiomePlayer.bundled(Runnable::run, PageGame.GSON), () -> true, pencils));
		pages.portraitScenery(BiomeStills.bundled(biomes, Runnable::run, () -> true));
		shell.pages(pages);
	}

	/** Shows the window a player's things. */
	void publish(PanelState state)
	{
		shell.publish(WindowSnapshot.of(now, state, true));
	}

	/** Shows a new player's window, with the intro at the line where the first creature is picked. */
	void introAtStarter(PanelState newPlayer, WindowLook look, int card)
	{
		IntroScript script = IntroScript.load(PageGame.GSON);
		IntroPage.Cast none = IntroPage.Cast.NONE;
		pages.intro((IntroPage.Cast) Proxy.newProxyInstance(IntroPage.Cast.class.getClassLoader(),
			new Class<?>[] {IntroPage.Cast.class}, (proxy, method, args) ->
			{
				if (method.getName().equals("ready"))
					return true;

				if (method.getName().equals("start"))
					return new IntroFlow(script, false, false, look, now);

				return method.getName().equals("creature") ? null : method.invoke(none, args);
			}));
		publish(newPlayer);
		openAtOnce();
		click(WindowPages.ID_INTRO_HEAR);
		settle();
		while (shell.introPage().flow().line().kind() != IntroScript.Kind.STARTER)
		{
			IntroScript.Kind kind = shell.introPage().flow().line().kind();
			click(kind == IntroScript.Kind.OPEN_JAR ? IntroPage.ID_JAR
				: kind == IntroScript.Kind.TALK ? IntroPage.ID_NEXT : IntroPage.ID_CONFIRM);
			settle();
		}

		click(IntroPage.cardId(card));
		settle();
	}

	/** Paints the window as it is now, its corner at the graphics' origin. */
	void paint(Graphics2D g)
	{
		WindowStyle.prepare(g);
		shell.paint(g, width, height, now);
	}

	/** Paints the window without showing it anywhere, so that what can be clicked is known. */
	void refresh()
	{
		Graphics2D g = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).createGraphics();
		paint(g);
		g.dispose();
	}

	/** Opens the window and lets it come to rest. */
	void openAtOnce()
	{
		shell.open(now);
		refresh();
		settle();
	}

	/** Lets every movement end. */
	void settle()
	{
		shell.focusLost(now);
		shell.onLeft();
		for (int i = 0; i < 4; i++)
		{
			now += 3000;
			refresh();
		}
	}

	/** Clicks the middle of something. */
	void click(String id)
	{
		for (Hit hit : shell.hits())
		{
			if (!hit.id().equals(id))
				continue;

			Rectangle at = hit.bounds();
			int x = at.x + at.width / 2;
			int y = at.y + at.height / 2;
			shell.onPressed(x, y, MouseEvent.BUTTON1, 0, now);
			shell.onReleased(x, y, MouseEvent.BUTTON1, now);
			shell.onLeft();
			return;
		}

		throw new IllegalStateException("nothing to click called " + id);
	}
}
