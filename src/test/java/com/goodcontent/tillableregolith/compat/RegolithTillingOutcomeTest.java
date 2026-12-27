package com.goodcontent.tillableregolith.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.world.InteractionResult;
import org.junit.jupiter.api.Test;

class RegolithTillingOutcomeTest {
    @Test void refusedStateWriteDoesNotEmitCommitEffects() {
        var effects = new AtomicInteger();
        assertEquals(InteractionResult.FAIL, RegolithFarmlandTilling.completeTilling(false, effects::incrementAndGet));
        assertEquals(0, effects.get());
        assertEquals(InteractionResult.CONSUME, RegolithFarmlandTilling.completeTilling(true, effects::incrementAndGet));
        assertEquals(1, effects.get());
    }
}
