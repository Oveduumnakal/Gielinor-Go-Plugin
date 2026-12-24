/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

/**
 * What the first-run intro says, loaded from {@code intro.json}: each line with its speaker, their emote, the picture
 * beside it, what the Man says meanwhile and what the player has to do on it. A file that is missing a part loads as
 * an empty script, and the intro is then not offered. Holds no RuneLite types.
 */
final class IntroScript
{
	/** Resource path of the bundled script, relative to this package. */
	static final String RESOURCE = "intro.json";

	/** Who says a line. */
	enum Speaker
	{
		/** The Wise Old Man, the host. */
		WOM("Wise Old Man"),

		/** The Man who lives in the jar. */
		MAN("Man"),

		/** The player's rival, who is only shown. */
		BRYN("Bryn");

		private final String label;

		Speaker(String label)
		{
			this.label = label;
		}

		/** @return the name the dialog box shows */
		String label()
		{
			return label;
		}
	}

	/** What a speaker does as they start a line. */
	enum Emote
	{
		/** Just standing. */
		NONE,
		/** A wave. */
		WAVE,
		/** A bow. */
		BOW,
		/** A shrug. */
		SHRUG,
		/** A cheer. */
		CHEER,
		/** Running about in fright. */
		PANIC,
		/** A nod. */
		YES,
		/** The mime of being shut in a glass box. */
		GLASS_BOX,
		/** A laugh. */
		LAUGH,
		/** Tears. */
		CRY,
		/** Applause. */
		CLAP
	}

	/** What the player does on a line. */
	enum Kind
	{
		/** Read it and move on. */
		TALK,
		/** Click the jar to see what is in it. */
		OPEN_JAR,
		/** Pick how battles are played and confirm. */
		BATTLE_TYPE,
		/** Pick the window's look and confirm. */
		THEME,
		/** Pick how the window opens and confirm. */
		ANIMATION,
		/** Pick the first creature. */
		STARTER
	}

	/** What is drawn beside a line, besides the speaker. */
	enum Picture
	{
		/** Nothing more. */
		NONE,
		/** The jar still shut, waiting for the player. */
		JAR_WAIT,
		/** The jar open, its guest outside. */
		JAR_OPEN,
		/** The jar closing again. */
		JAR_SHUT,
		/** The chart of the five combat styles. */
		STYLES,
		/** The player's rival. */
		RIVAL,
		/** The creature the player picked. */
		MINE
	}

	/** Something the Man says over his head while a line is on screen. It takes no input. */
	static final class Remark
	{
		private Emote emote;
		private String text;

		/** @return what the Man does as he says it */
		Emote emote()
		{
			return emote == null ? Emote.NONE : emote;
		}

		/** @return the words */
		String text()
		{
			return text;
		}

		private boolean sound()
		{
			return text != null && !text.trim().isEmpty();
		}
	}

	/** One line of the script. */
	static final class Line
	{
		private int section;
		private Speaker speaker;
		private Emote emote;
		private Kind kind;
		private Picture picture;
		private Boolean replay;
		private List<Remark> remarks;
		private String text;

		/** @return the part of the intro the line belongs to, counted from 1 */
		int section()
		{
			return section;
		}

		/** @return who says it */
		Speaker speaker()
		{
			return speaker;
		}

		/** @return what the Man says over his head while the line is on screen, in order; usually nothing */
		List<Remark> remarks()
		{
			return remarks == null ? Collections.emptyList() : remarks;
		}

		/** @return what the speaker does as the line starts */
		Emote emote()
		{
			return emote == null ? Emote.NONE : emote;
		}

		/** @return what the player does on it */
		Kind kind()
		{
			return kind == null ? Kind.TALK : kind;
		}

		/** @return what is drawn beside it */
		Picture picture()
		{
			return picture == null ? Picture.NONE : picture;
		}

		/** @return whether the line is said again when the intro is replayed */
		boolean replayed()
		{
			return replay == null || replay;
		}

		/** @return the words */
		String text()
		{
			return text;
		}

		private boolean sound()
		{
			return section > 0 && speaker != null && text != null && !text.trim().isEmpty()
				&& remarks().stream().allMatch(remark -> remark != null && remark.sound());
		}
	}

	/** The shape of the data file. */
	private static final class Data
	{
		private List<Line> lines;
		private Line replayEnd;
	}

	private final List<Line> first;
	private final List<Line> replay;

	private IntroScript(List<Line> first, List<Line> replay)
	{
		this.first = Collections.unmodifiableList(first);
		this.replay = Collections.unmodifiableList(replay);
	}

	/** @return a script with no lines */
	static IntroScript empty()
	{
		return new IntroScript(new ArrayList<>(), new ArrayList<>());
	}

	/**
	 * Reads the bundled script.
	 *
	 * @param gson the Gson to parse with
	 * @return the script, empty when the resource is missing or unsound
	 */
	static IntroScript load(Gson gson)
	{
		try (InputStream in = IntroScript.class.getResourceAsStream(RESOURCE))
		{
			if (in == null)
				return empty();

			return load(gson, new InputStreamReader(in, StandardCharsets.UTF_8));
		}
		catch (IOException e)
		{
			return empty();
		}
	}

	/**
	 * Reads a script from JSON.
	 *
	 * @param gson the Gson to parse with
	 * @param reader the JSON object
	 * @return the script, empty when the JSON is malformed, a line lacks its speaker, section or words, there is no
	 *     replay ending, or one of the four choices is not asked exactly once
	 */
	static IntroScript load(Gson gson, Reader reader)
	{
		Data data;
		try
		{
			data = gson.fromJson(reader, Data.class);
		}
		catch (JsonParseException e)
		{
			return empty();
		}

		if (data == null || data.lines == null || data.replayEnd == null || !data.replayEnd.sound())
			return empty();

		List<Line> replay = new ArrayList<>();
		for (Line line : data.lines)
		{
			if (line == null || !line.sound())
				return empty();

			if (line.replayed())
				replay.add(line);
		}

		for (Kind kind : new Kind[] {Kind.BATTLE_TYPE, Kind.THEME, Kind.ANIMATION, Kind.STARTER})
		{
			if (data.lines.stream()
				.filter(line -> line.kind() == kind)
				.count() != 1)
				return empty();
		}

		replay.add(data.replayEnd);
		return new IntroScript(new ArrayList<>(data.lines), replay);
	}

	/**
	 * Gives the lines in the order they are said.
	 *
	 * @param replayed true for a replay, which leaves out the starter and ends with its own line
	 * @return the lines; none for an empty script
	 */
	List<Line> lines(boolean replayed)
	{
		return replayed ? replay : first;
	}
}
