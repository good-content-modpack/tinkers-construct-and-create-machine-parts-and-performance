package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.diesel.DieselEngineData;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.jesz.createdieselgenerators.content.diesel_engine.EngineUpgrades;
import com.jesz.createdieselgenerators.content.diesel_engine.modular.ModularDieselEngineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.jesz.createdieselgenerators.content.diesel_engine.modular.ModularDieselEngineBlock", remap = false)
public abstract class DieselModularUpgradeMixin {
    @Redirect(method = "lambda$use$0", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
        target = "Lcom/jesz/createdieselgenerators/content/diesel_engine/modular/ModularDieselEngineBlockEntity;upgrade:Lcom/jesz/createdieselgenerators/content/diesel_engine/EngineUpgrades;"))
    private static void manufacturing$installTurbo(ModularDieselEngineBlockEntity clicked, EngineUpgrades installed,
        EngineUpgrades upgrade, Player player, ItemStack paid, Level level, BlockPos pos, ModularDieselEngineBlockEntity engine) {
        if (installed != EngineUpgrades.TURBOCHARGER) {
            clicked.setUpgrade(installed);
            return;
        }
        var controller = clicked.getControllerBE();
        var owner = controller == null ? clicked : controller;
        owner.setUpgrade(installed);
        if (!level.isClientSide) {
            // Native shrink changes only count; the context's stack still owns the paid NBT.
            ((DieselEngineData) owner).manufacturing$setTurbo(DieselEngineData.addon(paid));
            owner.notifyMultiUpdated();
        }
    }

    @Redirect(method = "lambda$onWrenched$1", at = @At(value = "INVOKE", target = "Lcom/jesz/createdieselgenerators/content/diesel_engine/EngineUpgrades;getItem()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack manufacturing$returnTurbo(EngineUpgrades upgrade, UseOnContext context, ModularDieselEngineBlockEntity engine) {
        var controller = engine.getControllerBE();
        return controller == null ? upgrade.getItem() : manufacturing$ratedUpgrade(upgrade, (DieselEngineData) controller);
    }

    @Redirect(method = "lambda$onWrenched$1", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
        target = "Lcom/jesz/createdieselgenerators/content/diesel_engine/modular/ModularDieselEngineBlockEntity;upgrade:Lcom/jesz/createdieselgenerators/content/diesel_engine/EngineUpgrades;"))
    private static void manufacturing$clearTurbo(ModularDieselEngineBlockEntity controller, EngineUpgrades replacement) {
        controller.setUpgrade(replacement);
        ((DieselEngineData) controller).manufacturing$setTurbo(null);
        controller.notifyMultiUpdated();
    }

    @Inject(method = "lambda$onRemove$2", at = @At("HEAD"))
    private static void manufacturing$recoverPaidLegacy(Level level, BlockPos pos, ModularDieselEngineBlockEntity engine, CallbackInfo ci) {
        // Older segment saves retained the paid rating but native CDG omitted their Upgrade key.
        // If no safe migration could run, let the native destruction path recover that paid item.
        if (!level.isClientSide && !engine.isController() && engine.getUpgrade() == EngineUpgrades.EMPTY
            && ((DieselEngineData) engine).manufacturing$turbo() != null) engine.setUpgrade(EngineUpgrades.TURBOCHARGER);
    }

    @Redirect(method = "lambda$onRemove$2", at = @At(value = "INVOKE", target = "Lcom/jesz/createdieselgenerators/content/diesel_engine/EngineUpgrades;getItem()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack manufacturing$dropTurbo(EngineUpgrades upgrade, Level level, BlockPos pos, ModularDieselEngineBlockEntity engine) {
        return manufacturing$ratedUpgrade(upgrade, (DieselEngineData) engine);
    }

    @Unique
    private static ItemStack manufacturing$ratedUpgrade(EngineUpgrades upgrade, DieselEngineData data) {
        var item = upgrade.getItem();
        var rating = data.manufacturing$turbo();
        if (upgrade == EngineUpgrades.TURBOCHARGER && rating != null) SettingsNbt.write(item.getOrCreateTag(), rating);
        return item;
    }
}
