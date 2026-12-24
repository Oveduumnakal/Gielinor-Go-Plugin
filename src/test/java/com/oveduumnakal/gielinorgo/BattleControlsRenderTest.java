/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Paints the battle controls offline: every page, both themes, several scales, with no text wider than its box. */
public class BattleControlsRenderTest
{
	private static final Species GOBLIN = new Species("Goblin", 13, CombatType.STAB);

	private static BattleView view()
	{
		Combatant mine = new Combatant(GOBLIN, "Archibald the Magnificent of the Northern Reaches", 42, 0.6)
			.moves(Arrays.asList(TestMoves.BITE, TestMoves.DRAGONFIRE));
		Combatant foe = new Combatant(GOBLIN, "Lesser demon with a very long name indeed", 17, 0.25);
		List<BattleView.Option> options = Arrays.asList(new BattleView.Option(1, "Imp", 9, 1.0),
			new BattleView.Option(3, "A creature with a rather long nickname", 4, 0.5));
		List<BattleView.ItemOption> items = Arrays.asList(new BattleView.ItemOption(ItemType.SMALL_SALVE, 3, options));
		return new BattleView(mine, foe, false, true, JarType.BRONZE, 12, 10, 0.7, options, items);
	}

	@Test
	public void everyPageDrawsInsideItsBox()
	{
		StringBuilder problems = new StringBuilder();
		for (WindowTheme theme : WindowTheme.values())
			for (double scale : new double[] {WindowFit.MIN_SCALE, 1.0, 2.0})
				for (String open : new String[] {"", "attack", "switch", "item"})
				{
					List<String> drawn = new ArrayList<>();
					BattleControlsModel model = new BattleControlsModel(choice ->
					{
					});
					model.show(view(), new BattleControlsModel.Keys("F1", "F2", "F3", "F5", "F4"));
					WindowStyle style = WindowStyle.of(theme, scale);
					BattleControlsModel.Layout layout = model.layout(style);
					if (!open.isEmpty())
					{
						Rectangle b = model.hits().stream().filter(h -> h.id().equals(open)).findFirst().get().bounds();
						model.onPressed(b.x + 2, b.y + 2, MouseEvent.BUTTON1);
						model.onReleased(b.x + 2, b.y + 2, MouseEvent.BUTTON1);
						layout = model.layout(style);
					}

					BufferedImage image = new BufferedImage(layout.size.width, layout.size.height,
						BufferedImage.TYPE_INT_ARGB);
					Graphics2D g = image.createGraphics();
					WindowStyle.prepare(g);
					new BattleControlsPainter((text, width, height, box) ->
					{
						if (width > box.width)
							drawn.add(text + " is " + width + " in " + box.width);
					}).paint(g, style, model, layout);
					g.dispose();
					for (String line : drawn)
						problems.append(theme).append(' ').append(scale).append(' ').append(open).append(": ")
							.append(line).append('\n');

					int middle = image.getRGB(layout.size.width / 2, layout.size.height / 2);
					assertTrue("something was painted", middle != 0);
				}

		assertEquals(problems.toString(), "", problems.toString());
	}
	/** The clients the labels are measured on: the Steam Deck, Full HD and 1440p. */
	private static final Dimension[] CLIENTS = {new Dimension(1280, 800), new Dimension(1920, 1080),
		new Dimension(2560, 1440)};

	/** The scales the controls are drawn at on those clients with the default window size, and the smallest one. */
	private static List<Double> clientScales()
	{
		List<Double> scales = new ArrayList<>();
		scales.add(WindowFit.MIN_SCALE);
		for (Dimension client : CLIENTS)
		{
			Dimension window = WindowFit.sizeFor(WindowFit.DEFAULT_FRACTION, client.width, client.height);
			scales.add(Math.max(WindowFit.MIN_SCALE, WindowFit.scale(window.width, window.height)));
		}

		return scales;
	}

	private static List<Move> allMoves()
	{
		Gson gson = new Gson();
		MoveTable table = DataFiles.read(MoveTable.RESOURCE, "moves", r -> MoveTable.load(gson, r), MoveTable::empty);
		JsonObject file = DataFiles.read(MoveTable.RESOURCE, "moves", r -> gson.fromJson(r, JsonObject.class),
			JsonObject::new);
		List<Move> moves = new ArrayList<>();
		for (JsonElement move : file.getAsJsonArray("moves"))
		{
			JsonObject written = move.getAsJsonObject();
			moves.add(table.find(written.get("id").getAsString()));
		}

		assertEquals(table.size(), moves.size());
		return moves;
	}

	private static void open(BattleControlsModel model, WindowStyle style, String id)
	{
		model.layout(style);
		Rectangle b = model.hits().stream().filter(h -> h.id().equals(id)).findFirst().get().bounds();
		model.onPressed(b.x + 2, b.y + 2, MouseEvent.BUTTON1);
		model.onReleased(b.x + 2, b.y + 2, MouseEvent.BUTTON1);
	}

	/** Adds a line to the problems for each button whose label is wider than the room the button gives it. */
	private static void measure(Graphics2D g, WindowStyle style, BattleControlsModel.Layout layout,
		StringBuilder problems)
	{
		for (BattleControlsModel.Button button : layout.buttons)
		{
			int slants = 2 * style.metrics().chipSlant;
			int room = button.bounds().width - slants;
			Font font = style.fitted(g, WindowFonts.Face.BOLD, WindowFonts.BODY_UNITS, button.label(), room);
			int width = g.getFontMetrics(font).stringWidth(button.label());
			if (width > room)
				problems.append(style.scale() + ": " + button.label() + " is " + width + " in " + room + "\n");
		}
	}

	private static BattleView knowing(List<Move> moves)
	{
		Combatant mine = new Combatant(GOBLIN, "Bob", 42, 0.6).moves(moves);
		Combatant foe = new Combatant(GOBLIN, "Foe", 17, 0.25);
		return new BattleView(mine, foe, false, true, JarType.BRONZE, 12, 10, 0.7, Collections.emptyList());
	}

	@Test
	public void everyMoveButtonShowsTheNameAndTheHintTellsTheRestInFull()
	{
		StringBuilder problems = new StringBuilder();
		BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics2D probe = scratch.createGraphics();
		WindowStyle.prepare(probe);
		for (double scale : clientScales())
		{
			WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_GLASS, WindowAnimation.SHARD, scale);
			for (Move move : allMoves())
			{
				List<String> hinted = new ArrayList<>();
				BattleControlsModel model = new BattleControlsModel(choice ->
				{
				});
				model.show(knowing(Arrays.asList(move, TestMoves.BITE)), BattleControlsModel.Keys.NONE);
				open(model, style, "attack");
				BattleControlsModel.Layout layout = model.layout(style);
				measure(probe, style, layout, problems);
				BattleControlsModel.Button button = layout.buttons.get(0);
				assertEquals(move.name(), button.label());
				assertTrue(button.tip(), button.tip().contains(move.describe()));

				model.onMoved(button.bounds().x + 2, button.bounds().y + 2);
				BufferedImage image = new BufferedImage(layout.size.width, layout.size.height,
					BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = image.createGraphics();
				WindowStyle.prepare(g);
				Rectangle hint = layout.hint;
				new BattleControlsPainter((text, width, height, box) ->
				{
					if (box.x == hint.x && box.y >= hint.y)
					{
						hinted.add(text);
						if (width > box.width || box.y + height > hint.y + hint.height)
							problems.append(scale).append(": the hint of ").append(move.name())
								.append(" leaves its box\n");
					}
				}).paint(g, style, model, layout);
				g.dispose();
				String shown = String.join(" ", hinted);
				if (!shown.equals(button.tip()))
					problems.append(scale).append(": the hint of ").append(move.name()).append(" reads '")
						.append(shown).append("'\n");
			}
		}

		probe.dispose();
		assertEquals(problems.toString(), "", problems.toString());
	}

	@Test
	public void noButtonOfAnyPageHasALabelWiderThanItsRoom()
	{
		Gson gson = new Gson();
		SpeciesTable species = DataFiles.read(SpeciesTable.RESOURCE, "species", r -> SpeciesTable.load(gson, r),
			() -> null);
		List<String> names = new ArrayList<>();
		for (Species one : species.all())
			names.add(one.name());

		names.add("WWWWWWWWWWWW");
		List<BattleView.Option> options = new ArrayList<>();
		for (int i = 0; i < names.size(); i++)
			options.add(new BattleView.Option(i + 1, names.get(i), XpRules.MAX_LEVEL, 1.0));

		List<BattleView.ItemOption> items = new ArrayList<>();
		for (ItemType type : ItemType.values())
			items.add(new BattleView.ItemOption(type, 999, options));

		StringBuilder problems = new StringBuilder();
		Graphics2D probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		WindowStyle.prepare(probe);
		for (double scale : clientScales())
		{
			WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_GLASS, WindowAnimation.SHARD, scale);
			for (String page : new String[] {"", "switch", "item", "target"})
			{
				BattleControlsModel model = new BattleControlsModel(choice ->
				{
				});
				Combatant mine = new Combatant(GOBLIN, "Bob", 42, 0.6);
				Combatant foe = new Combatant(GOBLIN, "Foe", 17, 0.25);
				model.show(new BattleView(mine, foe, false, true, JarType.BRONZE, 999, 10, 0.7, options, items),
					new BattleControlsModel.Keys("Ctrl+F12", "Ctrl+F12", "Ctrl+F12", "Ctrl+F12", "Ctrl+F12"));
				if (page.equals("switch"))
					open(model, style, "switch");
				else if (!page.isEmpty())
					open(model, style, "item");

				if (page.equals("target"))
					open(model, style, "item:0");

				measure(probe, style, model.layout(style), problems);
			}
		}

		probe.dispose();
		assertEquals(problems.toString(), "", problems.toString());
	}

	@Test
	public void aMoveWithNoUsesLeftIsGreyAndSaysWhy()
	{
		Gson gson = new Gson();
		MoveTable table = DataFiles.read(MoveTable.RESOURCE, "moves", r -> MoveTable.load(gson, r), MoveTable::empty);
		Move eat = table.find("eat");
		Combatant mine = new Combatant(GOBLIN, "Bob", 42, 0.6).moves(Arrays.asList(eat, TestMoves.BITE));
		Combatant foe = new Combatant(GOBLIN, "Foe", 17, 0.25);
		BattleControlsModel model = new BattleControlsModel(choice ->
		{
		});
		WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_DARK, 1.0);
		model.show(new BattleView(mine, foe, false, true, JarType.BRONZE, 12, 10, 0.7, Collections.emptyList()),
			BattleControlsModel.Keys.NONE);
		open(model, style, "attack");
		BattleControlsModel.Button button = model.layout(style).buttons.get(0);
		assertTrue(button.enabled());
		assertEquals(eat.describe() + " · 2 left", button.tip());

		mine.effects().spend(eat);
		mine.effects().spend(eat);
		model.show(new BattleView(mine, foe, false, true, JarType.BRONZE, 12, 10, 0.7, Collections.emptyList()),
			BattleControlsModel.Keys.NONE);
		button = model.layout(style).buttons.get(0);
		assertFalse(button.enabled());
		assertEquals("No uses left · " + eat.describe(), button.tip());
	}

	@Test
	public void everyHintOfTheMainPageIsShownInFull()
	{
		Combatant mine = new Combatant(GOBLIN, "Bob", 42, 0.6);
		Combatant foe = new Combatant(GOBLIN, "Foe", 17, 0.25);
		List<BattleView.Option> options = Arrays.asList(new BattleView.Option(1, "Imp", 9, 1.0));
		List<BattleView.ItemOption> items = Arrays.asList(new BattleView.ItemOption(ItemType.SMALL_SALVE, 3, options));
		List<BattleView> views = new ArrayList<>();
		for (JarType jar : JarType.values())
			views.add(new BattleView(mine, foe, false, true, jar, 1, 10, 0.7, options, items));

		views.add(new BattleView(mine, foe, false, false, null, 0, 10, 0.7, Collections.emptyList()));
		BattleView running = new BattleView(mine, foe, false, false, null, 0, 10, 0.7, Collections.emptyList());
		running.fleeChance(0.55);
		views.add(running);
		views.add(running.againstFriend("Ann", false));

		StringBuilder problems = new StringBuilder();
		for (WindowTheme theme : WindowTheme.values())
		{
			for (double scale : clientScales())
			{
				WindowStyle style = WindowStyle.of(theme, scale);
				for (BattleView view : views)
					checkHints(style, view, problems);
			}
		}

		assertEquals(problems.toString(), "", problems.toString());
	}

	/**
	 * Adds a line to the problems for each button of the view's main page whose hint is not drawn whole. No keys are
	 * set and jars are few, which leaves the buttons their shortest labels and so the box its narrowest.
	 */
	private static void checkHints(WindowStyle style, BattleView view, StringBuilder problems)
	{
		BattleControlsModel model = new BattleControlsModel(choice ->
		{
		});
		model.show(view, BattleControlsModel.Keys.NONE);
		BattleControlsModel.Layout layout = model.layout(style);
		for (BattleControlsModel.Button button : layout.buttons)
		{
			model.onMoved(button.bounds().x + 2, button.bounds().y + 2);
			BufferedImage image = new BufferedImage(layout.size.width, layout.size.height, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = image.createGraphics();
			WindowStyle.prepare(g);
			Rectangle hint = layout.hint;
			List<String> hinted = new ArrayList<>();
			new BattleControlsPainter((text, width, height, box) ->
			{
				if (box.x == hint.x && box.y >= hint.y)
					hinted.add(text);
			}).paint(g, style, model, layout);
			g.dispose();
			String shown = String.join(" ", hinted);
			String line = style.theme() + " " + style.scale() + ": '" + shown + "' for '" + button.tip() + "'\n";
			if (!shown.equals(button.tip()) && problems.indexOf(line) < 0)
				problems.append(line);
		}
	}
}
