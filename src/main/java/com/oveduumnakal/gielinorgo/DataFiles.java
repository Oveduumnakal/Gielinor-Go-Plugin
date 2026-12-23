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
import java.util.function.Function;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Reads the data files that come with the plugin. */
final class DataFiles
{
	private static final Logger log = LoggerFactory.getLogger(DataFiles.class);

	private DataFiles()
	{
	}

	/**
	 * Reads one data file. A file that is missing or cannot be read is logged, and the plugin goes on without it.
	 *
	 * @param <T> what the file holds
	 * @param resource the file's name
	 * @param what what the file holds, for the log
	 * @param parse turns the file's text into its contents
	 * @param fallback gives what to use instead when the file is missing or cannot be read
	 * @return the contents, or the fallback
	 */
	static <T> T read(String resource, String what, Function<Reader, T> parse, Supplier<T> fallback)
	{
		try (InputStream in = DataFiles.class.getResourceAsStream(resource))
		{
			if (in != null)
			{
				try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
				{
					return parse.apply(reader);
				}
			}

			log.warn("Gielinor Go: {} is missing", what);
		}
		catch (IOException e)
		{
			log.warn("Gielinor Go: could not read {}", what, e);
		}

		return fallback.get();
	}
}
