/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import static com.oveduumnakal.gielinorgo.BadgeParts.all;
import static com.oveduumnakal.gielinorgo.BadgeParts.arc;
import static com.oveduumnakal.gielinorgo.BadgeParts.box;
import static com.oveduumnakal.gielinorgo.BadgeParts.curved;
import static com.oveduumnakal.gielinorgo.BadgeParts.disc;
import static com.oveduumnakal.gielinorgo.BadgeParts.line;
import static com.oveduumnakal.gielinorgo.BadgeParts.list;
import static com.oveduumnakal.gielinorgo.BadgeParts.oval;
import static com.oveduumnakal.gielinorgo.BadgeParts.poly;
import static com.oveduumnakal.gielinorgo.BadgeParts.star;
import static com.oveduumnakal.gielinorgo.BadgeParts.turned;

/**
 * The emblem in the middle of each city's badge, one method for each city, named for what makes the place known. Every
 * emblem fits within 36 units of the middle. Holds no RuneLite types.
 */
final class BadgeEmblems
{
	private static final Color IVORY = new Color(0xF6F0DC);
	private static final Color WHITE = new Color(0xFFFFFF);
	private static final Color INK = new Color(0x2A2230);
	private static final Color SILVER = new Color(0xC9D1D9);
	private static final Color STEEL = new Color(0x8C96A0);
	private static final Color GOLDEN = new Color(0xFFD45C);
	private static final Color SAND = new Color(0xE8C887);
	private static final Color WOOD = new Color(0x9A6636);
	private static final Color LEAF = new Color(0x9BE06A);
	private static final Color FLAME = new Color(0xFF8A24);
	private static final Color RED = new Color(0xE8483C);
	private static final Color PALE = new Color(0xC4ECFF);
	private static final Color DEEP = new Color(0x1E5E8C);

	private BadgeEmblems()
	{
	}

	/** @return Lumbridge's castle tower */
	static List<BadgeParts.Part> castle()
	{
		return list(
			poly(IVORY, -22, 28, -12, 28, -12, 19, -5, 19, -5, 28, 5, 28, 5, 19, 12, 19, 12, 28, 22, 28, 22, 8, 16, 8,
				16, -26, -16, -26, -16, 8, -22, 8),
			poly(INK, -7, -26, -7, -12, 0, -5, 7, -12, 7, -26));
	}

	/** @return Draynor Village's vampyre fangs */
	static List<BadgeParts.Part> fangs()
	{
		return list(
			box(IVORY, -28, 10, 28, 22),
			poly(IVORY, -24, 12, -6, 12, -10, -8, -17, -28),
			poly(IVORY, 24, 12, 6, 12, 10, -8, 17, -28));
	}

	/** @return Al Kharid's desert sun */
	static List<BadgeParts.Part> sun()
	{
		return list(star(GOLDEN, 0, 0, 34, 19, 10), disc(IVORY, 0, 0, 14));
	}

	private static List<BadgeParts.Part> sword(Color color)
	{
		return list(
			poly(color, 0, 36, 6, 27, 6, -10, -6, -10, -6, 27),
			box(color, -15, -18, 15, -10),
			box(color, -4, -31, 4, -18));
	}

	/** @return Varrock's crossed swords */
	static List<BadgeParts.Part> swords()
	{
		return all(turned(sword(SILVER), 45), turned(sword(IVORY), -45));
	}

	/** @return Edgeville's dagger, for the edge of the Wilderness */
	static List<BadgeParts.Part> dagger()
	{
		return list(
			poly(SILVER, 0, 36, 9, 20, 7, -8, -7, -8, -9, 20),
			poly(WHITE, 0, 36, 0, -8, -7, -8, -9, 20),
			box(GOLDEN, -19, -16, 19, -7),
			box(WOOD, -5, -29, 5, -16),
			disc(GOLDEN, 0, -31, 6));
	}

	/** @return Pollnivneach's charmed snake */
	static List<BadgeParts.Part> snake()
	{
		return all(
			line(LEAF, 10, -22, -26, 0, -30, 18, -20, 12, -6, -12, 2, -16, 18, -2, 27, 12, 24),
			oval(LEAF, 17, 23, 10, 8),
			disc(INK, 19, 26, 2.5),
			line(RED, 3, 26, 21, 34, 18));
	}

	/** @return Nardah's drop of water */
	static List<BadgeParts.Part> waterDrop()
	{
		return list(
			curved(PALE, arc(0, -8, 23, 150, 390), 0, 35),
			oval(WHITE, -9, -11, 5, 9));
	}

	/** @return Sophanem's pyramid */
	static List<BadgeParts.Part> pyramid()
	{
		return list(
			poly(IVORY, 0, 28, -35, -22, 6, -22),
			poly(GOLDEN, 0, 28, 35, -22, 6, -22),
			disc(GOLDEN, 22, 22, 8));
	}

	/** @return Port Sarim's anchor */
	static List<BadgeParts.Part> anchor()
	{
		return all(
			disc(IVORY, 0, 26, 9),
			disc(INK, 0, 26, 4),
			box(IVORY, -4, -27, 4, 19),
			box(IVORY, -17, 7, 17, 14),
			line(IVORY, 8, -24, -8, -16, -22, 0, -28, 16, -22, 24, -8),
			poly(IVORY, -33, -10, -22, 4, -16, -12),
			poly(IVORY, 33, -10, 22, 4, 16, -12));
	}

	/** @return Taverley's druid leaf */
	static List<BadgeParts.Part> leaf()
	{
		return all(
			poly(LEAF, 0, 35, 18, 18, 24, -2, 15, -18, 0, -24, -15, -18, -24, -2, -18, 18),
			line(IVORY, 4, 0, -34, 0, 22),
			line(IVORY, 3, 0, -8, 13, 5),
			line(IVORY, 3, 0, 2, -12, 14));
	}

	/** @return Burthorpe's guard helmet */
	static List<BadgeParts.Part> helmet()
	{
		return list(
			curved(SILVER, arc(0, 2, 26, 0, 180), -26, -26, -10, -26, -10, -6, 10, -6, 10, -26, 26, -26),
			box(GOLDEN, -28, 0, 28, 8),
			box(GOLDEN, -4, -16, 4, 4));
	}

	/** @return Brimhaven's pineapple */
	static List<BadgeParts.Part> pineapple()
	{
		return all(
			poly(LEAF, -18, 32, -6, 22, 0, 37, 6, 22, 18, 32, 9, 8, -9, 8),
			oval(GOLDEN, 0, -10, 19, 23),
			line(WOOD, 3, -14, 2, 10, -28),
			line(WOOD, 3, -2, 10, 17, -14),
			line(WOOD, 3, 14, 2, -10, -28),
			line(WOOD, 3, 2, 10, -17, -14));
	}

	/** @return Falador's white star */
	static List<BadgeParts.Part> whiteStar()
	{
		return list(star(WHITE, 0, -2, 36, 15, 5));
	}

	/** @return Tai Bwo Wannai's carved mask */
	static List<BadgeParts.Part> mask()
	{
		return list(
			star(RED, 0, 18, 22, 9, 5),
			poly(SAND, -21, 22, 21, 22, 24, 0, 10, -32, -10, -32, -24, 0),
			poly(INK, -16, 12, -3, 5, -14, 1),
			poly(INK, 16, 12, 3, 5, 14, 1),
			box(INK, -11, -21, 11, -10),
			poly(IVORY, -7, -10, -3, -10, -5, -17),
			poly(IVORY, 7, -10, 3, -10, 5, -17));
	}

	/** @return Shilo Village's mined gem */
	static List<BadgeParts.Part> gem()
	{
		return list(
			poly(PALE, -17, 24, 17, 24, 33, 7, 0, -30, -33, 7),
			poly(WHITE, -17, 24, 17, 24, 10, 7, -10, 7),
			poly(WHITE, -10, 7, 10, 7, 0, -30));
	}

	/** @return Mor Ul Rek's flame */
	static List<BadgeParts.Part> flame()
	{
		return list(
			poly(FLAME, 2, 36, 12, 17, 20, 23, 25, -2, 18, -22, 0, -30, -18, -22, -25, -4, -15, 13, -8, 3),
			poly(GOLDEN, 3, 13, 13, -7, 9, -21, -4, -25, -12, -13, -5, -3));
	}

	/** @return Witchaven's witch's hat */
	static List<BadgeParts.Part> witchHat()
	{
		return list(
			poly(INK, 20, 32, 0, 28, -17, -13, 17, -13, 8, 17),
			poly(INK, -35, -14, 35, -14, 24, -26, -24, -26),
			box(GOLDEN, -17, -13, 17, -4),
			box(IVORY, -6, -13, 6, -4));
	}

	/** @return Port Khazard's sailing ship */
	static List<BadgeParts.Part> ship()
	{
		return list(
			box(WOOD, -3, -12, 3, 34),
			poly(IVORY, 5, 32, 29, -6, 5, -6),
			poly(IVORY, -5, 25, -24, -6, -5, -6),
			poly(SAND, -34, -11, 34, -11, 21, -28, -21, -28));
	}

	/** @return Catherby's fish */
	static List<BadgeParts.Part> fish()
	{
		return list(
			poly(IVORY, 12, 0, 34, 18, 28, 0, 34, -18),
			poly(IVORY, -34, 0, -20, 15, -2, 19, 15, 4, 15, -4, -2, -19, -20, -15),
			disc(INK, -21, 4, 4),
			poly(SILVER, -8, 12, -3, 0, -8, -12, -11, 0));
	}

	/** @return the Tree Gnome Village's toadstool */
	static List<BadgeParts.Part> toadstool()
	{
		return list(
			poly(IVORY, -10, 4, 10, 4, 15, -29, -15, -29),
			curved(RED, arc(0, 0, 33, 0, 180)),
			disc(WHITE, -15, 11, 6),
			disc(WHITE, 5, 22, 6),
			disc(WHITE, 19, 8, 5));
	}

	/** @return the Gnome Stronghold's Grand Tree */
	static List<BadgeParts.Part> tree()
	{
		return list(
			poly(SAND, -7, 8, 7, 8, 9, -17, 19, -31, -19, -31, -9, -17),
			disc(LEAF, -17, 6, 16),
			disc(LEAF, 17, 6, 16),
			disc(LEAF, 0, 18, 19));
	}

	/** @return Seers' Village's all-seeing eye */
	static List<BadgeParts.Part> eye()
	{
		return list(
			poly(IVORY, -36, 0, -24, 14, -12, 21, 0, 23, 12, 21, 24, 14, 36, 0, 24, -14, 12, -21, 0, -23, -12, -21,
				-24, -14),
			disc(DEEP, 0, 0, 15),
			disc(INK, 0, 0, 7),
			disc(WHITE, -5, 5, 3));
	}

	/** @return East Ardougne's crown */
	static List<BadgeParts.Part> crown()
	{
		return list(
			poly(GOLDEN, -31, -12, -33, 24, -15, 6, 0, 31, 15, 6, 33, 24, 31, -12),
			box(IVORY, -31, -24, 31, -14),
			disc(RED, -16, -4, 5),
			disc(RED, 0, 1, 5),
			disc(RED, 16, -4, 5));
	}

	/** @return Yanille's wizards' tower */
	static List<BadgeParts.Part> wizardTower()
	{
		return list(
			poly(IVORY, -13, 12, 13, 12, 17, -31, -17, -31),
			poly(RED, 0, 37, 21, 10, -21, 10),
			disc(INK, 0, -2, 5),
			poly(INK, -6, -31, -6, -21, 0, -16, 6, -21, 6, -31),
			star(GOLDEN, 25, 22, 9, 3, 4));
	}

	/** @return Rellekka's horned helmet */
	static List<BadgeParts.Part> hornedHelmet()
	{
		return list(
			poly(IVORY, -16, -2, -32, 4, -35, 32, -26, 17, -14, 11),
			poly(IVORY, 16, -2, 32, 4, 35, 32, 26, 17, 14, 11),
			curved(SILVER, arc(0, -6, 22, 0, 180)),
			box(GOLDEN, -24, -15, 24, -6),
			box(GOLDEN, -4, -26, 4, -6));
	}

	/** @return Miscellania's heart, for its royal courtship */
	static List<BadgeParts.Part> heart()
	{
		return list(
			poly(WHITE, 0, 17, 9, 28, 22, 29, 32, 18, 32, 4, 0, -30, -32, 4, -32, 18, -22, 29, -9, 28),
			oval(PALE, -18, 14, 5, 7));
	}

	/** @return Neitiznot's yak */
	static List<BadgeParts.Part> yak()
	{
		return all(
			line(IVORY, 7, -14, 9, -29, 14, -31, 31),
			line(IVORY, 7, 14, 9, 29, 14, 31, 31),
			poly(WOOD, -19, 18, 19, 18, 12, -28, -12, -28),
			oval(SAND, 0, -22, 15, 11),
			disc(INK, -8, 3, 4),
			disc(INK, 8, 3, 4),
			disc(INK, -5, -22, 2.5),
			disc(INK, 5, -22, 2.5));
	}

	/** @return Keldagrim's smithing hammer */
	static List<BadgeParts.Part> hammer()
	{
		return turned(list(
			box(WOOD, -5, -35, 5, 10),
			box(SILVER, -25, 8, 25, 30),
			box(WHITE, -25, 22, 25, 30),
			box(GOLDEN, -6, 8, 6, 30)), -35);
	}

	/** @return Etceteria's flower */
	static List<BadgeParts.Part> flower()
	{
		List<BadgeParts.Part> out = new ArrayList<>();
		for (int i = 0; i < 5; i++)
		{
			double a = Math.PI / 2 + 2 * Math.PI * i / 5;
			out.add(disc(IVORY, 20 * Math.cos(a), 20 * Math.sin(a), 14));
		}

		out.add(disc(GOLDEN, 0, 0, 12));
		return out;
	}

	/** @return Jatizso's pickaxe */
	static List<BadgeParts.Part> pickaxe()
	{
		return turned(all(
			line(WOOD, 8, 0, 20, 0, -32),
			line(SILVER, 10, -29, 6, -16, 19, 0, 23, 16, 19, 29, 6),
			disc(GOLDEN, 0, 22, 6)), -35);
	}

	/** @return Lunar Isle's crescent moon */
	static List<BadgeParts.Part> moon()
	{
		List<double[]> inner = arc(12, 6, 24, 262, 100);
		double[] tail = new double[inner.size() * 2];
		for (int i = 0; i < inner.size(); i++)
		{
			tail[2 * i] = inner.get(i)[0];
			tail[2 * i + 1] = inner.get(i)[1];
		}

		return list(curved(IVORY, arc(-1, -1, 31, 80, 285), tail), star(GOLDEN, 17, 8, 11, 4, 5));
	}

	/** @return the Troll Stronghold's mountain peaks */
	static List<BadgeParts.Part> mountains()
	{
		return list(
			poly(STEEL, -2, -24, 18, 14, 37, -24),
			poly(SILVER, -37, -24, -9, 29, 18, -24),
			poly(WHITE, -9, 29, 1, 10, -5, 14, -10, 8, -15, 13, -18, 12),
			poly(WHITE, 18, 14, 24, 2, 18, 6, 13, 3));
	}

	/** @return Port Phasmatys's ghost */
	static List<BadgeParts.Part> ghost()
	{
		return list(
			curved(WHITE, arc(0, 10, 23, 0, 180), -23, -30, -12, -21, 0, -30, 12, -21, 23, -30),
			oval(INK, -9, 11, 4.5, 7),
			oval(INK, 9, 11, 4.5, 7),
			oval(INK, 0, -7, 5, 6));
	}

	/** @return Canifis's wolf paw */
	static List<BadgeParts.Part> paw()
	{
		return list(
			oval(IVORY, 0, -14, 20, 16),
			oval(IVORY, -26, 3, 8, 11),
			oval(IVORY, -10, 20, 8, 12),
			oval(IVORY, 10, 20, 8, 12),
			oval(IVORY, 26, 3, 8, 11));
	}

	/** @return Mort'ton's gravestone */
	static List<BadgeParts.Part> gravestone()
	{
		return list(
			curved(SILVER, arc(0, 10, 21, 0, 180), -21, -26, 21, -26),
			box(INK, -3.5, -12, 3.5, 22),
			box(INK, -12, 6, 12, 13),
			box(LEAF, -30, -32, 30, -24));
	}

	/** @return Burgh de Rott's lantern */
	static List<BadgeParts.Part> lantern()
	{
		return all(
			line(SILVER, 5, -11, 22, -7, 33, 7, 33, 11, 22),
			poly(GOLDEN, -15, 16, 15, 16, 20, -19, -20, -19),
			oval(WHITE, 0, -3, 6, 11),
			box(INK, -19, 15, 19, 23),
			box(INK, -23, -28, 23, -19),
			line(INK, 3, -9, 15, -12, -19),
			line(INK, 3, 9, 15, 12, -19));
	}

	/** @return Slepe's church bell */
	static List<BadgeParts.Part> bell()
	{
		return list(
			disc(GOLDEN, 0, 28, 7),
			disc(GOLDEN, 0, -24, 8),
			poly(GOLDEN, -7, 27, 7, 27, 17, 16, 20, -8, 30, -20, -30, -20, -20, -8, -17, 16),
			box(IVORY, -22, -13, 22, -8));
	}

	/** @return Mos Le'Harmless's skull and crossbones */
	static List<BadgeParts.Part> skull()
	{
		return all(
			line(SILVER, 7, -28, -28, 28, 0),
			line(SILVER, 7, 28, -28, -28, 0),
			disc(IVORY, 0, 12, 21),
			box(IVORY, -11, -17, 11, 0),
			disc(INK, -9, 10, 6.5),
			disc(INK, 9, 10, 6.5),
			poly(INK, 0, 2, 4, -6, -4, -6),
			box(INK, -4.5, -17, -2.5, -10),
			box(INK, 2.5, -17, 4.5, -10));
	}

	private static List<BadgeParts.Part> link(Color color, double cx, double cy)
	{
		double[] ring = new double[34];
		for (int i = 0; i < 17; i++)
		{
			double a = 2 * Math.PI * i / 16;
			ring[2 * i] = cx + 19 * Math.cos(a);
			ring[2 * i + 1] = cy + 12 * Math.sin(a);
		}

		return line(color, 8, ring);
	}

	/** @return Meiyerditch's chain */
	static List<BadgeParts.Part> chain()
	{
		return turned(all(link(SILVER, -13, 0), link(IVORY, 13, 0)), 40);
	}

	/** @return Ver Sinhaza's bat */
	static List<BadgeParts.Part> bat()
	{
		return list(
			poly(RED, 0, 14, 7, 27, 11, 14, 36, 25, 32, -4, 22, 3, 16, -11, 8, -4, 0, -27, -8, -4, -16, -11, -22, 3,
				-32, -4, -36, 25, -11, 14, -7, 27),
			disc(GOLDEN, -4, 9, 2.5),
			disc(GOLDEN, 4, 9, 2.5));
	}

	/** @return Port Piscarilius's crab */
	static List<BadgeParts.Part> crab()
	{
		return all(
			line(RED, 5, -14, -10, -30, -14, -33, -25),
			line(RED, 5, 14, -10, 30, -14, 33, -25),
			line(RED, 5, -10, -16, -20, -24, -19, -32),
			line(RED, 5, 10, -16, 20, -24, 19, -32),
			line(RED, 6, -17, -2, -27, 12),
			line(RED, 6, 17, -2, 27, 12),
			curved(RED, arc(-25, 20, 12, 120, 420), -25, 20),
			curved(RED, arc(25, 20, 12, 120, 420), 25, 20),
			oval(RED, 0, -9, 21, 15),
			disc(WHITE, -7, 2, 5),
			disc(WHITE, 7, 2, 5),
			disc(INK, -7, 3, 2.5),
			disc(INK, 7, 3, 2.5));
	}

	/** @return Hosidius's apple */
	static List<BadgeParts.Part> apple()
	{
		return all(
			disc(RED, -10, -6, 20),
			disc(RED, 10, -6, 20),
			oval(RED, 0, -15, 15, 15),
			line(WOOD, 6, 0, 10, 3, 29),
			poly(LEAF, 4, 23, 15, 34, 28, 29, 17, 20),
			oval(WHITE, -17, 0, 4, 7));
	}

	/** @return Auburnvale's acorn */
	static List<BadgeParts.Part> acorn()
	{
		return all(
			curved(SAND, arc(0, -6, 20, 180, 270), 0, -34),
			curved(SAND, arc(0, -6, 20, 270, 360), -20, -6),
			curved(WOOD, arc(0, 2, 27, 0, 180)),
			box(WOOD, -27, -4, 27, 4),
			line(WOOD, 6, 0, 24, 6, 35));
	}

	/** @return Tal Teklan's feather */
	static List<BadgeParts.Part> feather()
	{
		return turned(all(
			poly(IVORY, 0, 37, 12, 24, 15, 6, 8, 2, 14, -3, 10, -17, 0, -23, -11, -15, -14, 2, -8, 7, -13, 13, -9,
				27),
			line(WOOD, 3.5, 0, 28, 0, -36)), -38);
	}

	/** @return Lovakengj's anvil */
	static List<BadgeParts.Part> anvil()
	{
		return list(
			poly(SILVER, -36, 17, -18, 20, 30, 20, 30, 6, 13, 2, 11, -10, 23, -25, -19, -25, -7, -10, -9, 2, -22, 6),
			box(WHITE, -18, 14, 30, 20),
			star(GOLDEN, 18, 31, 8, 3, 4));
	}

	/** @return Shayzien's war banner */
	static List<BadgeParts.Part> banner()
	{
		return all(
			line(SAND, 6, -22, -34, -22, 30),
			poly(IVORY, -19, 29, 31, 25, 19, 12, 31, -2, -19, -6),
			star(DEEP, -1, 12, 10, 4, 5),
			disc(GOLDEN, -22, 32, 6));
	}

	/** @return Arceuus's open book */
	static List<BadgeParts.Part> book()
	{
		return all(
			poly(WOOD, -36, 21, 0, 12, 36, 21, 36, -20, 0, -29, -36, -20),
			poly(IVORY, -31, 25, 0, 15, 0, -22, -31, -13),
			poly(WHITE, 31, 25, 0, 15, 0, -22, 31, -13),
			line(INK, 3, -24, 13, -7, 8),
			line(INK, 3, -24, 2, -7, -3),
			line(INK, 3, 7, 8, 24, 13),
			line(INK, 3, 7, -3, 24, 2));
	}

	/** @return Civitas illa Fortis's marble column */
	static List<BadgeParts.Part> column()
	{
		return list(
			box(IVORY, -15, -23, 15, 21),
			box(SAND, -9, -23, -5, 21),
			box(SAND, 5, -23, 9, 21),
			box(WHITE, -25, 20, 25, 31),
			disc(WHITE, -24, 22, 7),
			disc(WHITE, 24, 22, 7),
			box(WHITE, -25, -32, 25, -22));
	}
}
