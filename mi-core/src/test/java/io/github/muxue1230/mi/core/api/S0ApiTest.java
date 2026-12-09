package io.github.muxue1230.mi.core.api;

import io.github.muxue1230.mi.api.plc.PlcApi;
import io.github.muxue1230.mi.api.port.PortRateLimit;
import io.github.muxue1230.mi.api.port.TokenBucket;
import io.github.muxue1230.mi.api.unit.Units;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class S0ApiTest {
    @Test
    void tokenBucketStartsFullThenRefillsPerTick() {
        TokenBucket b = new TokenBucket(new PortRateLimit(10, 30));
        assertEquals(30, b.take(100, 0), "初始满桶，突发上限 30");
        assertEquals(0, b.take(5, 0), "同一 tick 不补充");
        assertEquals(20, b.take(100, 2), "两 tick 补 20");
        assertEquals(30, b.available(1_000), "补充不超过突发上限");
    }

    @Test
    void unlimitedBucketGrantsEverything() {
        TokenBucket b = new TokenBucket(PortRateLimit.UNLIMITED);
        assertEquals(1_000_000, b.take(1_000_000, 0));
        assertTrue(PortRateLimit.perTick(Long.MAX_VALUE).unlimited());
        assertEquals(new PortRateLimit(64, 1280), PortRateLimit.perTick(64), "默认突发为一秒的量");
        assertThrows(IllegalArgumentException.class, () -> new PortRateLimit(0, 1));
    }

    @Test
    void unitsAndPlcCost() {
        assertEquals(Units.BUCKET_MB, Units.CUBIC_METER_MB);
        assertEquals(2500, Units.cubicMeters(2.5));
        assertEquals(64, Units.STANDARD_STACK);
        assertEquals(2, Units.standardStacks(65));
        assertEquals(1, PlcApi.inventoryCost(0), "库存查询至少 1 单位");
        assertEquals(1, PlcApi.inventoryCost(64));
        assertEquals(16, PlcApi.inventoryCost(1000));
    }
}
