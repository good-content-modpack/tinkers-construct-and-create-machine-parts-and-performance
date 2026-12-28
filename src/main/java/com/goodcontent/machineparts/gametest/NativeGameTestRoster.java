package com.goodcontent.machineparts.gametest;

import com.mojang.logging.LogUtils;
import java.util.Arrays;
import java.util.List;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraftforge.event.server.ServerAboutToStartEvent;

/** Enabled only for the reviewed local GameTest launch, not a normal game/server. */
public final class NativeGameTestRoster {
    public static final String PROPERTY = "machine_parts.expectedGameTests";

    private NativeGameTestRoster() {}

    public static void verifyBeforeStart(ServerAboutToStartEvent event) {
        String expected = System.getProperty(PROPERTY);
        if (expected == null || !(event.getServer() instanceof GameTestServer)) return;
        var functions = GameTestRegistry.getAllTestFunctions();
        if (functions.stream().anyMatch(test -> !test.isRequired()))
            throw new IllegalStateException("Manufacturing fixture discovered a non-required GameTest");
        var observed = functions.stream().map(TestFunction::getTestName).sorted().toList();
        check(expected, observed);
        LogUtils.getLogger().info("MANUFACTURING_NATIVE_ROSTER {}", String.join(",", observed));
    }

    static void check(String expected, List<String> discovered) {
        var reviewed = Arrays.stream(expected.split(",", -1)).sorted().toList();
        if (reviewed.stream().anyMatch(String::isBlank) || reviewed.stream().distinct().count() != reviewed.size()
            || !reviewed.equals(discovered.stream().sorted().toList()))
            throw new IllegalStateException("Manufacturing GameTest IDs differ: expected " + reviewed + ", discovered " + discovered);
    }
}
