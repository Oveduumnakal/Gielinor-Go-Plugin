/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks the thread the pictures are made on (issue 620). */
public class PictureThreadTest
{
	@Test
	public void workRunsOnOurOwnLowPriorityThread() throws Exception
	{
		ExecutorService thread = PictureThread.start();
		try
		{
			Thread worker = thread.submit(Thread::currentThread).get(5, TimeUnit.SECONDS);

			assertEquals(PictureThread.NAME, worker.getName());
			assertEquals(Thread.MIN_PRIORITY, worker.getPriority());
			assertTrue(worker.isDaemon());
		}
		finally
		{
			thread.shutdownNow();
		}
	}

	@Test
	public void workHandedOverAfterItStoppedIsDropped()
	{
		ExecutorService thread = PictureThread.start();
		thread.shutdownNow();
		AtomicBoolean ran = new AtomicBoolean();

		thread.execute(() -> ran.set(true));

		assertFalse(ran.get());
	}
}
