/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The plugin's own threads for reading, painting and tracing pictures, so that RuneLite's one shared background
 * thread, which every plugin uses, is never held up by them.
 */
final class PictureThread
{
	/** The thread's name, as it shows in a thread dump. */
	static final String NAME = "gielinor-go-pictures";

	private PictureThread()
	{
	}

	/**
	 * Starts a thread that does one thing at a time, in the order given, below the priority of the game. Once it is
	 * shut down, work still handed to it is dropped without a word, since a last frame may be painted after that.
	 *
	 * @return the thread; shut it down when the plugin stops
	 */
	static ExecutorService start()
	{
		return new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), task ->
		{
			Thread thread = new Thread(task, NAME);
			thread.setDaemon(true);
			thread.setPriority(Thread.MIN_PRIORITY);
			return thread;
		}, new ThreadPoolExecutor.DiscardPolicy());
	}
}
