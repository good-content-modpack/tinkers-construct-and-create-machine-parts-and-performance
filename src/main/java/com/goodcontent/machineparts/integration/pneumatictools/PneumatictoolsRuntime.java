package com.goodcontent.machineparts.integration.pneumatictools;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.persistence.BoundedNbt;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import me.desht.pneumaticcraft.common.item.DrillBitItem;
import me.desht.pneumaticcraft.common.item.JackHammerItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

/** Settings-only runtime; physical TCon heads and their wear remain Better Compat Fixes-owned. */
public final class PneumatictoolsRuntime {
    public static final String BIT_STACK_TAG = "machine_parts:drill_bit";
    private static final String RETIRED_BIT_TAG = "machine_parts:retired_drill_bit";
    private static final String NATIVE_TCON_HEAD = "BetterContentTconPickHead";

    private PneumatictoolsRuntime() {}

    public static MachineSettings settings(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) return null;
        MachineSettings settings = SettingsNbt.read(stack.getTag(), id.toString());
        if (settings == null || !settings.properties().keySet().equals(Set.of("work_rate"))) return null;
        double rate = settings.properties().get("work_rate");
        return Double.isFinite(rate) && rate >= .75 && rate <= 1.5 ? settings : null;
    }

    public static boolean hasPhysicalHead(ItemStack jackhammer) {
        // This is a precedence guard only, not ownership of the installed head or wear payload.
        return jackhammer.hasTag() && jackhammer.getTag().contains(NATIVE_TCON_HEAD, Tag.TAG_COMPOUND);
    }

    public static ItemStack installedBit(ItemStack jackhammer) {
        JackHammerItem.DrillBitHandler handler = JackHammerItem.getDrillBitHandler(jackhammer);
        return handler == null ? ItemStack.EMPTY : handler.getStackInSlot(0);
    }

    public static double rate(ItemStack jackhammer) {
        if (hasPhysicalHead(jackhammer)) return 1;
        ItemStack bit = installedBit(jackhammer);
        MachineSettings bitSettings = bit.getItem() instanceof DrillBitItem ? activeSettings(bit) : null;
        // Bit rate replaces native bit-grade speed. A rated tool construction is a fallback,
        // never a second multiplier on top of a rated bit or a physical/wearing TCon head.
        MachineSettings selected = bitSettings == null ? activeSettings(jackhammer) : bitSettings;
        return selected == null ? 1 : selected.rate();
    }

    public static boolean canHarvest(ItemStack jackhammer, BlockState block) {
        if (hasPhysicalHead(jackhammer)) return true;
        MachineSettings tool = settings(jackhammer);
        ItemStack bit = installedBit(jackhammer);
        MachineSettings bitSettings = bit.getItem() instanceof DrillBitItem ? settings(bit) : null;
        return correctTier(tool, block) && correctTier(bitSettings, block);
    }

    public static boolean hasActiveRating(ItemStack jackhammer, ItemStack bit) {
        return activeSettings(jackhammer) != null || bit.getItem() instanceof DrillBitItem && activeSettings(bit) != null;
    }
    private static MachineSettings activeSettings(ItemStack stack) {
        var settings = settings(stack);
        return settings == null || settings.harvestTier() != null && resolveTier(settings.harvestTier()) == null ? null : settings;
    }
    private static Tier resolveTier(String name) {
        var id = ResourceLocation.tryParse(name);
        return id == null ? null : TierSortingRegistry.byName(id);
    }
    private static boolean correctTier(MachineSettings settings, BlockState block) {
        if (settings == null || settings.harvestTier() == null) return true;
        Tier tier = resolveTier(settings.harvestTier());
        // A stored, unresolvable tier must not bypass restrictions for targets requiring a tool.
        return tier == null ? !block.requiresCorrectToolForDrops() : TierSortingRegistry.isCorrectTierForDrops(tier, block);
    }

    public static ItemStack readStoredBit(ItemStack jackhammer, ItemStack nativeBit) {
        if (!(nativeBit.getItem() instanceof DrillBitItem) || nativeBit.isEmpty() || !jackhammer.hasTag()) return ItemStack.EMPTY;
        var rating = storedRatingFor(jackhammer.getTag().get(BIT_STACK_TAG), PneuDrillBitSource.id(nativeBit));
        if (rating == null) return ItemStack.EMPTY;
        var bit = nativeBit.copy();
        bit.getOrCreateTag().put(SettingsNbt.KEY, rating);
        return bit;
    }
    static Tag storedRatingFor(Tag saved, String nativeId) {
        if (nativeId.isEmpty() || !(saved instanceof CompoundTag tag) || !nativeId.equals(tag.getString("id"))
                || !tag.contains("Count", Tag.TAG_BYTE) || tag.getByte("Count") != 1) return null;
        return BoundedNbt.copyOrNull(tag.getCompound("tag").get(SettingsNbt.KEY));
    }

    public static void saveStoredBit(ItemStack jackhammer, ItemStack bit) {
        CompoundTag tag = jackhammer.getOrCreateTag();
        Tag rating = bit.getItem() instanceof DrillBitItem && bit.getCount() == 1 && bit.hasTag()
            ? BoundedNbt.copyOrNull(bit.getTag().get(SettingsNbt.KEY)) : null;
        String id = rating == null ? "" : PneuDrillBitSource.id(bit);
        Tag previous = tag.get(BIT_STACK_TAG);
        if (previous != null && (rating == null || storedRatingFor(previous, id) == null) && !tag.contains(RETIRED_BIT_TAG)) {
            // Keep one inert legacy copy, but never allow a future plain slot to reactivate it.
            Tag retired = BoundedNbt.copyOrNull(previous);
            if (retired != null) tag.put(RETIRED_BIT_TAG, retired);
        }
        if (id.isEmpty()) {
            tag.remove(BIT_STACK_TAG);
        } else {
            var snapshot = new CompoundTag();
            snapshot.putString("id", id);
            snapshot.putByte("Count", (byte) 1);
            var settings = new CompoundTag(); settings.put(SettingsNbt.KEY, rating);
            snapshot.put("tag", settings);
            tag.put(BIT_STACK_TAG, snapshot);
        }
    }
}
