/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/** Checks that the team's pictures are asked for ahead of time, under the ids the Switch pop-up uses (issue 545). */
public class TeamPortraitsTest
{
	/** A source that draws each picture at once and notes what it was asked for. */
	private static final class Noting implements PortraitSource
	{
		private final List<String> asked = new ArrayList<>();

		@Override
		public void request(String speciesName, Consumer<BufferedImage> onReady)
		{
			request(speciesName, 0, onReady);
		}

		@Override
		public void request(String speciesName, int npcId, Consumer<BufferedImage> onReady)
		{
			asked.add(PortraitSource.cacheKey(speciesName, npcId));
			onReady.accept(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB));
		}
	}

	@Test
	public void everyTeamPictureIsAskedForOnceBeforeAnythingShowsIt()
	{
		Noting source = new Noting();
		PortraitCache pictures = new PortraitCache(source, () -> 0L);
		List<CreatureView> team = PartyRig.team(3);

		pictures.prepare(team);
		pictures.prepare(team);

		assertEquals(3, source.asked.size());
		for (CreatureView creature : team)
			assertNotNull(pictures.image(creature.name(), creature.npcId()));

		assertEquals(3, source.asked.size());
	}

	@Test
	public void theSwitchPopUpAsksForTheSamePictureAsTheTeam()
	{
		Species goblin = new Gson().fromJson("{\"name\":\"Goblin\",\"level\":13,\"style\":\"STAB\",\"ids\":[101,102]}",
			Species.class);
		GoGame game = new GoGame(new SpeciesTable(Collections.singletonList(goblin)), new Random(7), () -> 0L,
			notice -> notice.text());
		game.data().team.add(new Creature("goblin", 10, 0L));
		game.data().team.add(new Creature("goblin", 12, 0L));
		Noting source = new Noting();
		PortraitCache pictures = new PortraitCache(source, () -> 0L);
		pictures.prepare(game.snapshot().team());
		int before = source.asked.size();

		List<FollowerOffer.Member> others = FollowerOffers.outOfBattle(game, 0L).others();

		assertEquals(1, others.size());
		for (FollowerOffer.Member member : others)
			pictures.image(member.species(), member.npcId());

		assertEquals(before, source.asked.size());
	}
}
