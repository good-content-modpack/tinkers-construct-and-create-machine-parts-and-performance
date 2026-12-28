package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.integration.compressed.CompressedVariant;
import com.goodcontent.machineparts.integration.compressed.TubeCost;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.lgmrszd.compressedcreativity.blocks.bracketed_pressure_tube.BracketedPressureTubeBlock;
import com.lgmrszd.compressedcreativity.blocks.bracketed_pressure_tube.BracketedPressureTubeBlockEntity;
import com.lgmrszd.compressedcreativity.index.CCMisc;
import me.desht.pneumaticcraft.api.pressure.PressureTier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.ItemStack;
import java.util.Optional;

/** Retain the original PNC tier and pressure network; only constrain the crafted tube's safe limit. */
public final class CompressedTubeMixin {
    private CompressedTubeMixin() {}
    @Mixin(value = BracketedPressureTubeBlockEntity.class, remap = false)
    public abstract static class NativeTube {
        @ModifyArg(method = "<init>(Lnet/minecraft/world/level/block/entity/BlockEntityType;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lme/desht/pneumaticcraft/api/pressure/PressureTier;I)V",
            at = @At(value = "INVOKE", target = "Lme/desht/pneumaticcraft/api/tileentity/IAirHandlerMachineFactory;createAirHandler(Lme/desht/pneumaticcraft/api/pressure/PressureTier;I)Lme/desht/pneumaticcraft/api/tileentity/IAirHandlerMachine;"), index = 0)
        private PressureTier manufacturing$boundedTier(PressureTier original) {
            return new PressureTier() {
                private float factor() {
                    var variant = CompressedVariant.get(NativeTube.this);
                    return (float) Math.min(1, variant == null ? 1 : variant.property("pressure_envelope"));
                }
                @Override public float getDangerPressure() { return original.getDangerPressure() * factor(); }
                @Override public float getCriticalPressure() { return original.getCriticalPressure() * factor(); }
            };
        }
    }
    @Mixin(value = BracketedPressureTubeBlock.class, remap = false)
    public abstract static class BracketApplication {
        @Unique private static final ThreadLocal<MachineSettings> manufacturing$beforeRemoval = new ThreadLocal<>();
        @Inject(method = "removeBracket", at = @At("HEAD"))
        private void manufacturing$captureTube(BlockGetter world, BlockPos pos, boolean inWorld, CallbackInfoReturnable<Optional<ItemStack>> result) {
            manufacturing$beforeRemoval.remove();
            var block = world.getBlockEntity(pos);
            if (block instanceof BracketedPressureTubeBlockEntity tube) {
                var id = ForgeRegistries.BLOCKS.getKey(tube.getBlockState().getBlock());
                if (id != null) {
                    var settings = SettingsNbt.read(tube.saveWithoutMetadata(), id.toString());
                    if (TubeCost.validEnvelope(settings)) manufacturing$beforeRemoval.set(settings);
                }
            }
        }
        @Inject(method = "removeBracket", at = @At("RETURN"), cancellable = true)
        private void manufacturing$returnConfiguredNativeTube(BlockGetter world, BlockPos pos, boolean inWorld, CallbackInfoReturnable<Optional<ItemStack>> result) {
            var previous = manufacturing$beforeRemoval.get();
            manufacturing$beforeRemoval.remove();
            if (previous == null || result.getReturnValue().isEmpty()) return;
            ItemStack nativeTube = result.getReturnValue().get();
            var id = ForgeRegistries.ITEMS.getKey(nativeTube.getItem());
            if (id == null || !id.getNamespace().equals("pneumaticcraft")) return;
            double envelope = previous.properties().get("pressure_envelope");
            SettingsNbt.write(nativeTube.getOrCreateTag(), SettingsNbt.inherit(id.toString(), "pressure_envelope", previous));
        }
        @Inject(method = "getRequiredItems", at = @At("RETURN"), cancellable = true)
        private void manufacturing$schematicConfiguredNativeTube(BlockState state, net.minecraft.world.level.block.entity.BlockEntity entity,
            CallbackInfoReturnable<ItemRequirement> result) {
            if (!(entity instanceof BracketedPressureTubeBlockEntity tube) || !tube.getBlockState().is(state.getBlock())) return;
            var sourceId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
            if (sourceId == null) return;
            var settings = SettingsNbt.read(tube.saveWithoutMetadata(), sourceId.toString());
            if (!TubeCost.validEnvelope(settings)) return;
            var nativeCost = result.getReturnValue();
            if (nativeCost.isInvalid() || nativeCost.getRequiredItems().size() != 1) return;
            var required = nativeCost.getRequiredItems().get(0);
            var nativeItem = required.stack.copy();
            var itemId = ForgeRegistries.ITEMS.getKey(nativeItem.getItem());
            if (itemId == null || !itemId.getNamespace().equals("pneumaticcraft")) return;
            var encoded = SettingsNbt.tryInheritedRecord(itemId.toString(), TubeCost.PROPERTY, settings);
            if (encoded == null) { result.setReturnValue(ItemRequirement.INVALID); return; }
            nativeItem.getOrCreateTag().put(SettingsNbt.KEY, encoded);
            var wanted = SettingsNbt.read(nativeItem.getTag(), itemId.toString());
            result.setReturnValue(new ItemRequirement(new ItemRequirement.StackRequirement(nativeItem, required.usage) {
                @Override public boolean matches(ItemStack offered) {
                    return offered.is(stack.getItem()) && TubeCost.matches(itemId.toString(), wanted, offered.getTag());
                }
            }));
        }
        @Inject(method = "getCloneItemStack", at = @At("RETURN"))
        private void manufacturing$pickConfiguredNativeTube(BlockState state, net.minecraft.world.phys.HitResult ray,
            BlockGetter world, BlockPos pos, net.minecraft.world.entity.player.Player player, CallbackInfoReturnable<ItemStack> result) {
            var block = world.getBlockEntity(pos);
            if (!(block instanceof BracketedPressureTubeBlockEntity tube)) return;
            var sourceId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
            var outputId = ForgeRegistries.ITEMS.getKey(result.getReturnValue().getItem());
            if (sourceId == null || outputId == null || !outputId.getNamespace().equals("pneumaticcraft")) return;
            var settings = SettingsNbt.read(tube.saveWithoutMetadata(), sourceId.toString());
            if (!TubeCost.validEnvelope(settings)) return;
            SettingsNbt.write(result.getReturnValue().getOrCreateTag(),
                SettingsNbt.inherit(outputId.toString(), "pressure_envelope", settings));
        }
        @Redirect(method = "usingBracketOnPressureTube", at = @At(value = "INVOKE", target = "Lcom/lgmrszd/compressedcreativity/index/CCMisc;setBlockAndUpdateKeepAir(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
        private static void manufacturing$carryConfiguredTube(Level level, BlockPos pos, BlockState target) {
            var before = level.getBlockEntity(pos);
            var sourceId = ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos).getBlock());
            var targetId = ForgeRegistries.BLOCKS.getKey(target.getBlock());
            MachineSettings source = before == null || sourceId == null ? null : SettingsNbt.read(before.saveWithoutMetadata(), sourceId.toString());
            CCMisc.setBlockAndUpdateKeepAir(level, pos, target);
            if (!TubeCost.validEnvelope(source) || targetId == null || !targetId.getNamespace().equals("compressedcreativity")) return;
            double envelope = source.properties().get("pressure_envelope");
            var result = new net.minecraft.nbt.CompoundTag();
            SettingsNbt.write(result, SettingsNbt.inherit(targetId.toString(), "pressure_envelope", source));
            var variant = CompressedVariant.get(level.getBlockEntity(pos));
            if (variant == null && level.getBlockEntity(pos) instanceof com.simibubi.create.foundation.blockEntity.SmartBlockEntity smart) {
                variant = new CompressedVariant(smart); smart.attachBehaviourLate(variant);
            }
            if (variant != null) variant.install(result);
        }
    }
}
