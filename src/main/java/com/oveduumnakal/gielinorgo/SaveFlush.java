/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.nio.channels.OverlappingFileLockException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.function.Supplier;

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

	/** Runs the next try of a flush. A seam, so tests do not wait. */
	interface Later
	{
		/**
		 * Runs work after a while, without holding up the caller.
		 *
		 * @param work the work
		 * @param ms how long from now, in milliseconds
		 */
		void run(Runnable work, long ms);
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
	 * @param later runs the tries after the first, so no thread is kept waiting between them
	 * @return true once a try went through, false when every try met a locked file; failed on any other error
	 */
	static CompletableFuture<Boolean> flush(Runnable send, Later later)
	{
		CompletableFuture<Boolean> done = new CompletableFuture<>();
		attempt(send, later, 1, done);
		return done;
	}

	private static void attempt(Runnable send, Later later, int attempt, CompletableFuture<Boolean> done)
	{
		try
		{
			if (sent(send))
				done.complete(true);
			else if (attempt >= FLUSH_TRIES)
				done.complete(false);
			else
				later.run(() -> attempt(send, later, attempt + 1, done), FLUSH_WAIT_MS);
		}
		catch (RuntimeException e)
		{
			done.completeExceptionally(e);
		}
	}

	/** Tries once, and tells whether it went through or met a locked file. */
	private static boolean sent(Runnable send)
	{
		try
		{
			send.run();
			return true;
		}
		catch (OverlappingFileLockException e)
		{
			return false;
		}
	}

	/**
	 * Hands work to the thread that owns the game and tells when it is finished, so a caller on another thread never
	 * reads the game while that thread changes it.
	 *
	 * @param thread queues work on the owning thread
	 * @param work the work to start there, which gives what is still to be waited for
	 * @return done once that is done, failed when either failed
	 */
	static Future<Void> handOver(Consumer<Runnable> thread, Supplier<CompletableFuture<Boolean>> work)
	{
		CompletableFuture<Void> done = new CompletableFuture<>();
		thread.accept(() ->
		{
			try
			{
				work.get().whenComplete((result, e) ->
				{
					if (e == null)
						done.complete(null);
					else
						done.completeExceptionally(e);
				});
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
