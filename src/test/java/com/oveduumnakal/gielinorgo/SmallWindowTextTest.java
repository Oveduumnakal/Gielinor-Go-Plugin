/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The words that were cut off in a window about 533 px wide (#772), each gone through with all its longest values
 * at 533 and 640 px: the Release selected and view buttons, a Party row's tag, the Summary's move names and the wild
 * Info card's lines and chips.
 */
public class SmallWindowTextTest
{
	private static final int[] WIDTHS = {533, 640};

	private static int height(int width)
	{
		return (int) Math.round(width * (double) WindowFit.DESIGN_H / WindowFit.DESIGN_W);
	}

	private static WindowStyle style(int width)
	{
		return WindowStyle.of(WindowTheme.RUNELITE_DARK,
			Math.max(WindowFit.MIN_SCALE, WindowFit.scale(width, height(width))));
	}

	private static PartyRig rig(List<CreatureView> team, int width)
	{
		PartyRig rig = new PartyRig();
		rig.width = width;
		rig.height = height(width);
		rig.publish(PartyRig.state(team), true);
		rig.open();
		return rig;
	}

	private static CreatureView creature(StatRolls rolls, List<Move> moves, List<Move> pending)
	{
		return new CreatureView("Imp", 30, 0.4, 0.9, Rarity.RARE, CombatType.SLASH, false, null, rolls, 0, moves,
			pending, 3).withGender(Gender.FEMALE);
	}

	private static List<String> texts(PartyRig rig)
	{
		rig.drawn.clear();
		rig.paint();
		List<String> texts = new ArrayList<>();
		for (PartyRig.Drawn d : rig.drawn)
			texts.add(d.text);

		return texts;
	}

	private static List<Move> allMoves() throws Exception
	{
		MoveTable table;
		JsonObject root;
		try (Reader reader = new InputStreamReader(MoveTable.class.getResourceAsStream(MoveTable.RESOURCE),
			StandardCharsets.UTF_8))
		{
			root = new Gson().fromJson(reader, JsonObject.class);
		}

		try (Reader reader = new InputStreamReader(MoveTable.class.getResourceAsStream(MoveTable.RESOURCE),
			StandardCharsets.UTF_8))
		{
			table = MoveTable.load(new Gson(), reader);
		}

		List<Move> moves = new ArrayList<>();
		for (JsonElement entry : root.getAsJsonArray("moves"))
		{
			String id = entry.getAsJsonObject()
				.get("id")
				.getAsString();
			moves.add(table.find(id));
		}

		return moves;
	}

	@Test
	public void theStorageButtonsHoldTheirWordsInASmallWindow()
	{
		Graphics2D g = WidgetKit.graphics(WidgetKit.canvas(1, 1));
		for (int width : WIDTHS)
		{
			WindowStyle style = style(width);
			Rectangle body = WindowLayout.of(width, height(width)).body;
			FontMetrics small = g.getFontMetrics(style.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS));
			StorageControls.Layout controls = StorageControls.layout(body, style, small, true, true,
				StorageQuery.NONE);
			int slants = 2 * style.metrics().chipSlant;
			for (StorageMode mode : StorageMode.values())
				assertFits(g, style, WindowFonts.Face.BOLD, mode.label(), controls.view().width - slants);

			Rectangle release = controls.release();
			WindowFonts.Face face = style.buttonFace(g, release.width, StoragePage.releaseLabel(SaveData.STORAGE_SIZE));
			for (int count = 0; count <= SaveData.STORAGE_SIZE; count++)
				assertFits(g, style, face, StoragePage.releaseLabel(count), release.width - slants);

			assertFits(g, style, face, "Tick all shown", controls.tickAll().width - slants);
		}
	}

	private static void assertFits(Graphics2D g, WindowStyle style, WindowFonts.Face face, String text, int room)
	{
		int wide = g.getFontMetrics(style.fitted(g, face, WindowFonts.BODY_UNITS, text, room)).stringWidth(text);
		assertTrue(text + " is " + wide + " px in " + room, wide <= room);
	}

	@Test
	public void aPartyRowShowsEveryTagWholeInASmallWindow()
	{
		for (int width : WIDTHS)
		{
			for (StatRolls.Rating rating : StatRolls.Rating.values())
			{
				int roll = rating == StatRolls.Rating.WEAK ? StatRolls.MIN
					: rating == StatRolls.Rating.AVERAGE ? 0
					: rating == StatRolls.Rating.STRONG ? 2 : StatRolls.MAX;
				StatRolls rolls = new StatRolls(roll, roll, roll, roll, Temperament.BRAVE);
				assertEquals(rating, rolls.rating());
				if (rating == StatRolls.Rating.AVERAGE)
					continue;

				PartyRig rig = rig(Collections.singletonList(creature(rolls, Collections.emptyList(),
					Collections.emptyList())), width);
				assertTrue(width + " " + rating, texts(rig).contains(rating.label()));
			}
		}
	}

	@Test
	public void theSummaryShowsEveryMoveNameWholeInASmallWindow() throws Exception
	{
		StatRolls rolls = new StatRolls(0, 0, 0, 0, Temperament.BRAVE);
		List<Move> all = allMoves();
		for (int width : WIDTHS)
		{
			for (int from = 0; from < all.size(); from += SummaryContent.MAX_MOVES)
			{
				List<Move> four = all.subList(from, Math.min(all.size(), from + SummaryContent.MAX_MOVES));
				PartyRig rig = rig(Collections.singletonList(creature(rolls, four, Collections.emptyList())), width);
				rig.click(WindowPages.rowId(0));
				List<String> texts = texts(rig);
				for (Move move : four)
					assertTrue(width + " " + move.name() + " in " + texts, texts.contains(move.name()));
			}

			for (Move move : all)
			{
				PartyRig rig = rig(Collections.singletonList(creature(rolls, Collections.emptyList(),
					Collections.singletonList(move))), width);
				rig.click(WindowPages.rowId(0));
				List<String> texts = texts(rig);
				assertTrue(width + " pending " + move.name() + " in " + texts,
					texts.contains(move.name()) || texts.contains(SummaryContent.NEW_MOVE_PREFIX + move.name()));
			}
		}
	}

	@Test
	public void theInfoCardHoldsEveryLineAndEveryChip()
	{
		SpeciesTable species = DataFiles.read(SpeciesTable.RESOURCE, "species",
			r -> SpeciesTable.load(new Gson(), r), () -> null);
		Graphics2D g = WidgetKit.graphics(WidgetKit.canvas(1, 1));
		BubblePainter painter = new BubblePainter();
		for (int width : WIDTHS)
		{
			WindowStyle style = style(width);
			FontMetrics small = g.getFontMetrics(style.font(WindowFonts.Face.SMALL, WindowFonts.SMALL_UNITS));
			Map<Boolean, Integer> besidesChips = new HashMap<>();
			for (Species one : species.all())
			{
				for (boolean underground : new boolean[] {false, true})
				{
					WildEntry entry = new WildEntry(1, one, 5, one.level(), false, underground);
					for (JarType jar : JarType.values())
						assertTrue(jar.label(), small.stringWidth(jar.label() + " jar 100%")
							<= style.px(BubblePainter.CARD_UNITS) - 2 * style.px(8));

					WildCardContent content = WildCardContent.of(entry, null, true).withChain(999);
					Dimension size = painter.cardSize(g, content, style);
					int inner = size.width - 2 * style.px(8);
					for (String line : new String[] {WildCardContent.KNOCKED_OUT_LINE, WildCardContent.FLEE_LINE,
						content.chainLine(), content.words()})
						assertTrue(width + " " + one.name() + " '" + line + "' in " + inner,
							line == null || small.stringWidth(line) <= inner);

					List<Point> places = BubblePainter.chipPlaces(g, content.chips(), inner, style);
					assertEquals(content.chips().size(), places.size());
					for (int i = 0; i < places.size(); i++)
					{
						int right = places.get(i).x + style.chipWidth(g, content.chips().get(i).label());
						assertTrue(width + " " + one.name() + " chip " + content.chips().get(i).label(),
							right <= inner);
					}

					int rest = size.height - places.get(places.size() - 1).y;
					boolean words = !content.words().isEmpty();
					assertEquals(one.name() + ": the card grows by the rows its chips take",
						(int) besidesChips.computeIfAbsent(words, key -> rest), rest);
				}
			}
		}
	}
}
