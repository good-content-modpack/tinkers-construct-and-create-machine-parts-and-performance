package com.goodcontent.machineparts.integration.compressed;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "machine_parts")
public final class AirDriveControls {
    private AirDriveControls() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void adjust(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()
            || !player.mayBuild() || player.isSpectator() || event.getUseBlock() == Event.Result.DENY
            || !event.getLevel().mayInteract(player, event.getPos())
            || !(event.getLevel().getBlockEntity(event.getPos()) instanceof AirDrive drive)) return;
        if (!event.getLevel().isClientSide) {
            int before = drive.manufacturing$setting();
            drive.manufacturing$adjust(player.isShiftKeyDown());
            int target = drive.manufacturing$setting();
            player.displayClientMessage(Component.literal(before == target ? "Disconnect the other drive first" :
                "Target: " + Math.abs(target) + " RPM " + (target < 0 ? "(reverse)" : "(forward)")
                    + " · Sneak to reverse"), true);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }
}
