package com.liveon;

import java.util.EnumSet;
import org.junit.Test;
import static com.liveon.RankMemory.Found.*;
import static org.junit.Assert.*;

public class RankMemoryTest
{
	@Test
	public void remembersUntilTheBankIsSeenAgain()
	{
		RankMemory memory = new RankMemory();
		memory.update(EnumSet.of(FIRE), false);
		assertFalse(memory.bankKnown);
		memory.update(EnumSet.of(FIRE, QUIVER), true);
		memory = RankMemory.parse(memory.text());
		assertTrue(memory.bankKnown);
		assertEquals(EnumSet.of(FIRE, QUIVER, INFERNAL), memory.update(EnumSet.of(INFERNAL), false));
		assertEquals("a sold item leaves with the next bank", EnumSet.of(FIRE), memory.update(EnumSet.of(FIRE), true));
	}

	@Test
	public void readsThePetsPage()
	{
		RankMemory memory = new RankMemory();
		assertTrue(memory.readPets("Obtained: 16/72"));
		assertFalse("the same again is not news", memory.readPets("Obtained: 16/72"));
		assertFalse(memory.readPets("Obtained: 80/72"));
		assertFalse(memory.readPets("Obtained: 1/0"));
		assertFalse(memory.readPets("nothing"));
		memory = RankMemory.parse(memory.text());
		assertEquals(16, memory.pets);
		assertEquals(72, memory.petSlots);
	}

	@Test
	public void ignoresUnreadableText()
	{
		assertEquals("", RankMemory.parse(null).text());
		assertEquals("bank,fire", RankMemory.parse("bank, fire ,x,pets=a/b,").text());
	}
}
