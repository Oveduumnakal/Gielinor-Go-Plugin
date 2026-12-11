/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which badge each champion's city has: the outline of the stone, its colour and the emblem on it. Within a league no
 * two cities share an outline or a colour. Holds no RuneLite types.
 */
final class CityBadges
{
	/** The outline of a badge, a few straight sides so each facet is large enough to see. */
	enum Frame
	{
		SHIELD(-40, 42, 40, 42, 40, -6, 24, -32, 0, -48, -24, -32, -40, -6),
		COFFIN(-22, 48, 22, 48, 42, 20, 24, -48, -24, -48, -42, 20),
		ROUND(0, 49, 29, 40, 47, 15, 47, -15, 29, -40, 0, -49, -29, -40, -47, -15, -47, 15, -29, 40),
		OCTAGON(-20, 47, 20, 47, 47, 20, 47, -20, 20, -47, -20, -47, -47, -20, -47, 20),
		HEXAGON(0, 50, 43, 25, 43, -25, 0, -50, -43, -25, -43, 25),
		EYE(-53, 0, -30, 29, 0, 43, 30, 29, 53, 0, 30, -29, 0, -43, -30, -29),
		DIAMOND(0, 53, 28, 28, 52, 0, 28, -28, 0, -53, -28, -28, -52, 0, -28, 28),
		SQUARE(-30, 45, 30, 45, 45, 30, 45, -30, 30, -45, -30, -45, -45, -30, -45, 30),
		PENTAGON(0, 51, 50, 14, 31, -44, -31, -44, -50, 14),
		BANNER(-42, 45, 0, 40, 42, 45, 42, -22, 0, -50, -42, -22),
		DROP(0, 52, 28, 23, 42, -8, 31, -36, 0, -49, -31, -36, -42, -8, -28, 23),
		WIDE(-30, 40, 30, 40, 53, 0, 30, -40, -30, -40, -53, 0),
		OVAL(0, 52, 28, 40, 40, 14, 40, -14, 28, -40, 0, -52, -28, -40, -40, -14, -40, 14, -28, 40),
		GEM(-28, 44, 28, 44, 50, 16, 0, -51, -50, 16),
		HEPTAGON(0, 50, 39, 31, 49, -11, 22, -45, -22, -45, -49, -11, -39, 31);

		private final double[] corners;

		Frame(double... corners)
		{
			this.corners = corners;
		}

		/** @return the corners, each an x and a y */
		double[][] outline()
		{
			return BadgeParts.points(corners);
		}
	}

	/** One city's badge. */
	static final class Design
	{
		private final Frame frame;
		private final Color color;
		private final List<BadgeParts.Part> emblem;

		private Design(Frame frame, Color color, List<BadgeParts.Part> emblem)
		{
			this.frame = frame;
			this.color = color;
			this.emblem = emblem;
		}

		/** @return the outline of the stone */
		Frame frame()
		{
			return frame;
		}

		/** @return the colour of the stone */
		Color color()
		{
			return color;
		}

		/** @return the emblem's shapes, in the order they are painted */
		List<BadgeParts.Part> emblem()
		{
			return emblem;
		}
	}

	private static final Color GREEN = new Color(0x3F9A4C);
	private static final Color PURPLE = new Color(0x7040A0);
	private static final Color ORANGE = new Color(0xE0852A);
	private static final Color RED = new Color(0xC0362F);
	private static final Color BLUE = new Color(0x3869C4);
	private static final Color TEAL = new Color(0x249A96);
	private static final Color PINK = new Color(0xC8528E);
	private static final Color BROWN = new Color(0x86542E);
	private static final Color SLATE = new Color(0x5C6B80);
	private static final Color OLIVE = new Color(0x7E8C26);
	private static final Color NAVY = new Color(0x2E3F8E);
	private static final Color CRIMSON = new Color(0x8E2438);
	private static final Color SKY = new Color(0x3496CC);
	private static final Color OCHRE = new Color(0xB48222);

	private static final Map<String, Design> BADGES = badges();

	private CityBadges()
	{
	}

	/**
	 * @param champion a champion's id
	 * @return the badge of its city, or null when it has none
	 */
	static Design of(String champion)
	{
		return BADGES.get(champion);
	}

	/** @return the ids of the champions that have a badge */
	static Set<String> ids()
	{
		return BADGES.keySet();
	}

	private static Map<String, Design> badges()
	{
		Map<String, Design> map = new HashMap<>();
		misthalin(map);
		asgarnia(map);
		kandarin(map);
		fremennik(map);
		morytania(map);
		kourend(map);
		return Collections.unmodifiableMap(map);
	}

	private static void put(Map<String, Design> map, String id, Frame frame, Color color,
		List<BadgeParts.Part> emblem)
	{
		map.put(id, new Design(frame, color, emblem));
	}

	private static void misthalin(Map<String, Design> map)
	{
		put(map, "lumbridge", Frame.SHIELD, GREEN, BadgeEmblems.castle());
		put(map, "draynor-village", Frame.COFFIN, PURPLE, BadgeEmblems.fangs());
		put(map, "al-kharid", Frame.ROUND, ORANGE, BadgeEmblems.sun());
		put(map, "varrock", Frame.OCTAGON, RED, BadgeEmblems.swords());
		put(map, "edgeville", Frame.PENTAGON, SLATE, BadgeEmblems.dagger());
		put(map, "pollnivneach", Frame.SQUARE, OLIVE, BadgeEmblems.snake());
		put(map, "nardah", Frame.DROP, SKY, BadgeEmblems.waterDrop());
		put(map, "sophanem", Frame.GEM, OCHRE, BadgeEmblems.pyramid());
	}

	private static void asgarnia(Map<String, Design> map)
	{
		put(map, "port-sarim", Frame.ROUND, NAVY, BadgeEmblems.anchor());
		put(map, "taverley", Frame.OVAL, GREEN, BadgeEmblems.leaf());
		put(map, "burthorpe", Frame.SHIELD, BROWN, BadgeEmblems.helmet());
		put(map, "brimhaven", Frame.DROP, TEAL, BadgeEmblems.pineapple());
		put(map, "falador", Frame.HEXAGON, BLUE, BadgeEmblems.whiteStar());
		put(map, "tai-bwo-wannai", Frame.COFFIN, ORANGE, BadgeEmblems.mask());
		put(map, "shilo-village", Frame.GEM, PINK, BadgeEmblems.gem());
		put(map, "mor-ul-rek", Frame.OCTAGON, CRIMSON, BadgeEmblems.flame());
	}

	private static void kandarin(Map<String, Design> map)
	{
		put(map, "witchaven", Frame.PENTAGON, SLATE, BadgeEmblems.witchHat());
		put(map, "port-khazard", Frame.BANNER, RED, BadgeEmblems.ship());
		put(map, "catherby", Frame.WIDE, SKY, BadgeEmblems.fish());
		put(map, "tree-gnome-village", Frame.OVAL, OLIVE, BadgeEmblems.toadstool());
		put(map, "tree-gnome-stronghold", Frame.HEPTAGON, GREEN, BadgeEmblems.tree());
		put(map, "seers-village", Frame.EYE, TEAL, BadgeEmblems.eye());
		put(map, "east-ardougne", Frame.SQUARE, PURPLE, BadgeEmblems.crown());
		put(map, "yanille", Frame.GEM, NAVY, BadgeEmblems.wizardTower());
	}

	private static void fremennik(Map<String, Design> map)
	{
		put(map, "rellekka", Frame.SHIELD, BROWN, BadgeEmblems.hornedHelmet());
		put(map, "miscellania", Frame.ROUND, PINK, BadgeEmblems.heart());
		put(map, "neitiznot", Frame.BANNER, SKY, BadgeEmblems.yak());
		put(map, "keldagrim", Frame.OCTAGON, ORANGE, BadgeEmblems.hammer());
		put(map, "etceteria", Frame.OVAL, PURPLE, BadgeEmblems.flower());
		put(map, "jatizso", Frame.PENTAGON, SLATE, BadgeEmblems.pickaxe());
		put(map, "lunar-isle", Frame.HEXAGON, NAVY, BadgeEmblems.moon());
		put(map, "troll-stronghold", Frame.WIDE, TEAL, BadgeEmblems.mountains());
	}

	private static void morytania(Map<String, Design> map)
	{
		put(map, "port-phasmatys", Frame.DROP, TEAL, BadgeEmblems.ghost());
		put(map, "canifis", Frame.ROUND, BROWN, BadgeEmblems.paw());
		put(map, "mort-ton", Frame.COFFIN, SLATE, BadgeEmblems.gravestone());
		put(map, "burgh-de-rott", Frame.SQUARE, OLIVE, BadgeEmblems.lantern());
		put(map, "slepe", Frame.BANNER, NAVY, BadgeEmblems.bell());
		put(map, "mos-le-harmless", Frame.HEPTAGON, CRIMSON, BadgeEmblems.skull());
		put(map, "meiyerditch", Frame.OCTAGON, RED, BadgeEmblems.chain());
		put(map, "ver-sinhaza", Frame.DIAMOND, PURPLE, BadgeEmblems.bat());
	}

	private static void kourend(Map<String, Design> map)
	{
		put(map, "port-piscarilius", Frame.WIDE, BLUE, BadgeEmblems.crab());
		put(map, "hosidius", Frame.ROUND, GREEN, BadgeEmblems.apple());
		put(map, "auburnvale", Frame.OVAL, ORANGE, BadgeEmblems.acorn());
		put(map, "tal-teklan", Frame.DROP, TEAL, BadgeEmblems.feather());
		put(map, "lovakengj", Frame.SQUARE, CRIMSON, BadgeEmblems.anvil());
		put(map, "shayzien", Frame.SHIELD, RED, BadgeEmblems.banner());
		put(map, "arceuus", Frame.GEM, PURPLE, BadgeEmblems.book());
		put(map, "civitas-illa-fortis", Frame.DIAMOND, OCHRE, BadgeEmblems.column());
	}
}
