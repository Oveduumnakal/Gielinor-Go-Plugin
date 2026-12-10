/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.nio.channels.OverlappingFileLockException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import java.util.function.Consumer;

/**
 * Writes a game to the account it was loaded from. The game, the persistence and the account are passed in, never
 * read from the plugin, so a save that is queued or that runs while the account changes still writes the right game
 * to the right place.
 */
final class SaveFlush
{
	/**
	 * Tries a flush to disk makes before it gives up. RuneLite's own save on shutdown holds the profile file for about
	 * a second, network sync included; twelve tries a quarter second apart wait about three seconds, well inside the
	 * ten seconds RuneLite allows for shutdown work.
	 */
	static final int FLUSH_TRIES = 12;

	/** Wait between two tries of a flush, in milliseconds. */
	static final long FLUSH_WAIT_MS = 250L;

	/** Waits between two tries of a flush. A seam, so tests do not sleep. */
	interface Sleeper
	{
		/**
		 * Waits.
		 *
		 * @param ms how long, in milliseconds
		 * @throws InterruptedException when the thread is interrupted while it waits
		 */
		void sleep(long ms) throws InterruptedException;
	}

	private SaveFlush()
	{
	}

	/**
	 * Writes the config to disk, trying again while another save of the same file holds it. RuneLite saves the profile
	 * on shutdown too, and a second save of the same file in the same program throws
	 * {@link OverlappingFileLockException} instead of waiting for the first to finish.
	 *
	 * @param send writes the config to disk, such as {@code ConfigManager::sendConfig}
	 * @param sleeper waits between tries
	 * @return true once a try went through, false when every try met a locked file or the wait was interrupted
	 */
	static boolean flush(Runnable send, Sleeper sleeper)
	{
		for (int attempt = 1; ; attempt++)
		{
			try
			{
				send.run();
				return true;
			}
			catch (OverlappingFileLockException e)
			{
				if (attempt >= FLUSH_TRIES)
					return false;
			}

			try
			{
				sleeper.sleep(FLUSH_WAIT_MS);
			}
			catch (InterruptedException e)
			{
				Thread.currentThread().interrupt();
				return false;
			}
		}
	}

	/**
	 * Hands work to the thread that owns the game and tells when it has run, so a caller on another thread never reads
	 * the game while that thread changes it.
	 *
	 * @param thread queues work on the owning thread
	 * @param work the work to run there
	 * @return done once the work has run, failed when it threw
	 */
	static Future<Void> handOver(Consumer<Runnable> thread, Runnable work)
	{
		CompletableFuture<Void> done = new CompletableFuture<>();
		thread.accept(() ->
		{
			try
			{
				work.run();
				done.complete(null);
			}
			catch (RuntimeException e)
			{
				done.completeExceptionally(e);
			}
		});
		return done;
	}

	/**
	 * Writes the game when it has unsaved progress.
	 *
	 * @param game the game to write; nothing happens when null
	 * @param persistence where the save goes
	 * @param profileKey the config key of the account the game was loaded from, or null for the current account
	 * @param unsaved whether the caller already knows of unsaved progress
	 * @return whether a save was written
	 */
	static boolean write(GoGame game, GoPersistence persistence, String profileKey, boolean unsaved)
	{
		if (game == null || persistence == null)
			return false;

		boolean pending = unsaved | game.takeDirty();
		if (!pending)
			return false;

		persistence.save(game.data(), profileKey);
		return true;
	}
}
