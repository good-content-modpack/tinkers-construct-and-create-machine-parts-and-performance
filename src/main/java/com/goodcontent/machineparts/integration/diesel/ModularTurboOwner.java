package com.goodcontent.machineparts.integration.diesel;

import com.goodcontent.machineparts.api.MachineSettings;
import net.minecraft.core.BlockPos;

/** Upgrade identity and its paid rating must move together to the native controller. */
public final class ModularTurboOwner {
    private ModularTurboOwner() {}

    public static boolean recoverLegacy(BlockPos segmentPos, BlockPos controllerPos,
                                        boolean controllerEmpty, DieselEngineData segment, DieselEngineData controller,
                                        Runnable transferNativeUpgrade) {
        if (segment == controller || !controllerEmpty || controller.manufacturing$turbo() != null) return false;
        // Do not erase legacy data across two independently persisted chunks. If it
        // cannot be migrated, the item is still recoverable by breaking that segment.
        if (segmentPos.getX() >> 4 != controllerPos.getX() >> 4 || segmentPos.getZ() >> 4 != controllerPos.getZ() >> 4)
            return false;
        MachineSettings legacy = segment.manufacturing$turbo();
        if (legacy == null) return false;
        transferNativeUpgrade.run();
        controller.manufacturing$setTurbo(legacy);
        segment.manufacturing$setTurbo(null);
        return true;
    }
}
