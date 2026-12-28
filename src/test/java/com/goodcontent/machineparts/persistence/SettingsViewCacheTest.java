package com.goodcontent.machineparts.persistence;

import com.goodcontent.machineparts.integration.littlelogistics.RapidTransferCarry;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

class SettingsViewCacheTest {
    record View(double rate, String tier, String output) {}

    @Test void cachedRecordSurvivesEqualCopiesAndRefreshesBothRateAndTierAfterReplacement() {
        var cache = new SettingsViewCache<View>();
        var reads = new AtomicInteger();
        BiFunction<CompoundTag, String, View> decode = (holder, output) -> {
            reads.incrementAndGet();
            var data = holder.getCompound(SettingsNbt.KEY);
            return new View(data.getDouble("rate"), data.getString("tier"), output);
        };
        var nativeData = new CompoundTag();
        var owned = new CompoundTag();
        nativeData.put(SettingsNbt.KEY, owned);
        owned.putDouble("rate", 1.2);
        owned.putString("tier", "iron");
        var first = cache.resolve(nativeData, "a", decode);
        assertSame(first, cache.resolve(nativeData.copy(), "a", decode));
        nativeData.putString("unrelated", "ignore");
        assertSame(first, cache.resolve(nativeData, "a", decode));
        assertEquals(1, reads.get());
        owned.putDouble("rate", .8);
        owned.putString("tier", "stone");
        assertEquals(new View(.8, "stone", "a"), cache.resolve(nativeData, "a", decode));
        assertEquals(new View(.8, "stone", "b"), cache.resolve(nativeData, "b", decode));
        assertEquals(3, reads.get());
    }

    @Test void continuousHopperRatingsDoNotRoundToBaselineOrBankAcrossRateChanges() {
        for (double rate : new double[] {.98, 1.02}) {
            var carry = new RapidTransferCarry();
            carry.observeRate(rate);
            int paid = 100;
            for (int i = 0; i < 100; i++) if (carry.adjustmentDue()) paid += rate < 1 ? -1 : 1;
            assertEquals(rate < 1 ? 98 : 102, paid);
        }
        var carry = new RapidTransferCarry();
        carry.observeRate(.98);
        for (int i = 0; i < 49; i++) assertFalse(carry.adjustmentDue());
        carry.observeRate(1);
        carry.observeRate(.98);
        assertFalse(carry.adjustmentDue());
    }
}
