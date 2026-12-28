package com.goodcontent.machineparts.persistence;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import java.util.Objects;
import java.util.function.BiFunction;

/** Attached to one runtime owner. Never keeps a mutable input or an unbounded invalid record. */
public final class SettingsViewCache<T> {
    private String output;
    private Tag saved;
    private T value;
    private boolean ready;

    public T resolve(CompoundTag holder, String expected, BiFunction<CompoundTag, String, T> decode) {
        Tag raw = holder == null ? null : holder.get(SettingsNbt.KEY);
        if (ready && Objects.equals(expected, output) && Objects.equals(raw, saved)) return value;
        Tag snapshot = BoundedNbt.copyOrNull(raw);
        value = decode.apply(holder, expected);
        output = expected;
        saved = snapshot;
        ready = raw == null || snapshot != null;
        return value;
    }
}
