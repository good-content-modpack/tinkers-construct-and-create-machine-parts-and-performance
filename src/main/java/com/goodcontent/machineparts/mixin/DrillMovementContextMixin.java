package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.create.DrillEngineering;
import com.goodcontent.machineparts.persistence.SettingsViewCache;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = MovementContext.class, remap = false)
public abstract class DrillMovementContextMixin implements DrillEngineering.MovementSettings {
    @Unique private final SettingsViewCache<DrillEngineering.State> manufacturing$cutterCache = new SettingsViewCache<>();

    @Override public DrillEngineering.State manufacturing$resolveCutter(CompoundTag holder, String output) {
        return manufacturing$cutterCache.resolve(holder, output, DrillEngineering::evaluate);
    }
}
