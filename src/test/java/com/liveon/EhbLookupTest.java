package com.liveon;

import org.junit.Test;
import static org.junit.Assert.*;

public class EhbLookupTest
{
	@Test
	public void retriesAloneUntilItIsFound()
	{
		EhbLookup lookup = new EhbLookup();
		assertFalse("The clan server is asked first", lookup.retryDue("limao", 1000));
		assertTrue(lookup.begin("limao", 1000));
		assertFalse("One question at a time", lookup.begin("limao", 1000));
		lookup.finished("limao", false, 1000);
		assertFalse(lookup.retryDue("limao", 10999));
		assertTrue(lookup.retryDue("limao", 11000));
		assertTrue(lookup.begin("limao", 11000));
		lookup.finished("limao", false, 11000);
		assertFalse(lookup.retryDue("limao", 30999));
		assertTrue(lookup.retryDue("limao", 31000));
		assertTrue(lookup.begin("limao", 31000));
		lookup.finished("limao", true, 31000);
		assertFalse(lookup.retryDue("limao", Long.MAX_VALUE));
		assertFalse("Repeated clicks do not repeat the question", lookup.begin("limao", 32000));
		assertTrue(lookup.begin("limao", 31000 + 600000));
	}

	@Test
	public void neverWaitsMoreThanFiveMinutes()
	{
		EhbLookup lookup = new EhbLookup();
		long now = 0;
		for (int attempt = 0; attempt < 40; attempt++)
		{
			assertTrue(lookup.begin("limao", now));
			lookup.finished("limao", false, now);
			now += 300000;
			assertTrue(lookup.retryDue("limao", now));
		}
	}

	@Test
	public void anotherAccountStartsOver()
	{
		EhbLookup lookup = new EhbLookup();
		assertTrue(lookup.begin("limao", 0));
		assertTrue(lookup.begin("milico", 0));
		lookup.finished("limao", true, 0);
		assertFalse("The late answer belongs to the other account", lookup.begin("milico", 0));
	}
}
