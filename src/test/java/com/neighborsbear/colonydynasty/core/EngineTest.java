package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EngineTest {
    @Test
    void theKeysRoundTrip() {
        for (Engine engine : Engine.values()) {
            assertEquals(engine, Engine.byKey(engine.key()));
        }
        assertNull(Engine.byKey("boat"));
    }

    @Test
    void theNumbersMatchTheSpec() {
        assertEquals(120, Engine.RAM.durability);
        assertEquals(4, Engine.TOWER.pushers);
        assertEquals(48, Engine.TOWER.logs);
        assertEquals(8, Engine.CATAPULT.string);
        assertEquals(6, Engine.LADDER.logs);
    }

    @Test
    void thePercentIsClamped() {
        assertEquals(50, Engine.percent(60, 120));
        assertEquals(0, Engine.percent(-5, 120));
        assertEquals(100, Engine.percent(500, 120));
        assertEquals(0, Engine.percent(5, 0));
    }
}
