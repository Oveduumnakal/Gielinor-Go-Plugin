/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import com.google.gson.JsonParseException;

/**
 * Turns the save's JSON into the text that is stored, and back. RuneLite limits how long one setting may be, and a
 * full save as plain JSON is longer than that, so it is stored gzipped and Base64 encoded behind {@link #PREFIX}. Text
 * without the prefix is a save from before this, and is read as it is.
 */
final class SaveCodec
{
	/** What a compressed save starts with. JSON cannot start this way. */
	static final String PREFIX = "gz1:";

	private SaveCodec()
	{
	}

	/**
	 * Compresses a save.
	 *
	 * @param json the save as JSON
	 * @return the text to store
	 */
	static String pack(String json)
	{
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (OutputStream zip = new GZIPOutputStream(bytes))
		{
			zip.write(json.getBytes(StandardCharsets.UTF_8));
		}
		catch (IOException e)
		{
			throw new IllegalStateException("Compressing in memory cannot fail", e);
		}

		return PREFIX + Base64.getEncoder().encodeToString(bytes.toByteArray());
	}

	/**
	 * Reads stored text back to JSON.
	 *
	 * @param stored the stored text, compressed or plain
	 * @return the save as JSON
	 * @throws JsonParseException if compressed text is damaged
	 */
	static String unpack(String stored)
	{
		if (!stored.startsWith(PREFIX))
			return stored;

		try
		{
			String encoded = stored.substring(PREFIX.length()).trim();
			byte[] bytes = Base64.getDecoder().decode(encoded);
			ByteArrayOutputStream json = new ByteArrayOutputStream();
			try (InputStream zip = new GZIPInputStream(new ByteArrayInputStream(bytes)))
			{
				byte[] buffer = new byte[8192];
				for (int read = zip.read(buffer); read >= 0; read = zip.read(buffer))
					json.write(buffer, 0, read);
			}

			return new String(json.toByteArray(), StandardCharsets.UTF_8);
		}
		catch (IOException | IllegalArgumentException e)
		{
			throw new JsonParseException("The compressed save is damaged", e);
		}
	}
}
