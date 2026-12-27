package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.integration.pneupressure.PneupressureBuild;
import com.goodcontent.machineparts.persistence.BoundedNbt;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import me.desht.pneumaticcraft.common.block.entity.AbstractPneumaticCraftBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AbstractPneumaticCraftBlockEntity.class, remap = false)
public abstract class PneupressureBlockEntityMixin implements PneupressureBuild {
    @Unique private Tag pneupressure$settings;
    @Unique private ResourceLocation pneupressure$decodedId;
    @Unique private MachineSettings pneupressure$decoded;
    @Override public Tag pneupressure$raw() { return pneupressure$settings; }
    @Override public MachineSettings pneupressure$decoded(ResourceLocation id) {
        if (id == null || pneupressure$settings == null) return null;
        if (!id.equals(pneupressure$decodedId)) {
            pneupressure$decoded = PneupressureBuild.decode(pneupressure$settings, id);
            pneupressure$decodedId = id;
        }
        return pneupressure$decoded;
    }
    @Unique private void pneupressure$replace(Tag record) {
        pneupressure$settings = BoundedNbt.copyOrNull(record);
        pneupressure$decodedId = null;
        pneupressure$decoded = null;
    }
    @Override public void pneupressure$install(Tag raw) {
        var block = (BlockEntity) (Object) this;
        if (!PneupressureBuild.owns(block)) return;
        pneupressure$replace(raw);
        block.setChanged();
    }
    @Inject(method = "load", at = @At("TAIL"), remap = true)
    private void pneupressure$load(CompoundTag tag, CallbackInfo ci) {
        pneupressure$replace(PneupressureBuild.owns((BlockEntity) (Object) this) && tag.contains(SettingsNbt.KEY, Tag.TAG_COMPOUND)
            ? tag.get(SettingsNbt.KEY) : null);
    }
    @Inject(method = "saveAdditional", at = @At("TAIL"), remap = true)
    private void pneupressure$save(CompoundTag tag, CallbackInfo ci) {
        pneupressure$writeSettings(tag);
    }
    @Inject(method = "serializeExtraItemData", at = @At("TAIL"))
    private void pneupressure$itemData(CompoundTag tag, boolean preserve, CallbackInfo ci) {
        pneupressure$writeSettings(tag);
    }
    @Unique private void pneupressure$writeSettings(CompoundTag tag) {
        if (!PneupressureBuild.owns((BlockEntity) (Object) this)) return;
        var snapshot = BoundedNbt.copyOrNull(pneupressure$settings);
        if (snapshot != null) tag.put(SettingsNbt.KEY, snapshot);
    }
}
