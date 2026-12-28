package com.goodcontent.machineparts.recipe;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.VanillaIngredientSerializer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Plain-JVM vanilla item registry setup, never a Forge or Minecraft launch. */
public final class RecipeUnitBootstrap {
    private static boolean ready;
    private RecipeUnitBootstrap() {}
    public static synchronized void items() {
        if (ready) return;
        SharedConstants.tryDetectVersion();
        try { Bootstrap.bootStrap(); }
        catch (ExceptionInInitializerError plainJvm) {
            Throwable error = plainJvm;
            while (error != null && !(error instanceof NoSuchMethodException &&
                    "net.minecraftforge.network.NetworkEvent.<init>()".equals(error.getMessage()))) error = error.getCause();
            if (error == null) throw plainJvm;
            try {
                if (new ItemStack(Items.FURNACE).getItem() != Items.FURNACE)
                    throw new IllegalStateException("Missing initialized vanilla items");
            } catch (RuntimeException | LinkageError unusable) {
                plainJvm.addSuppressed(unusable);
                throw plainJvm;
            }
        }
        if (CraftingHelper.getID(VanillaIngredientSerializer.INSTANCE) == null)
            CraftingHelper.register(ResourceLocation.parse("minecraft:item"), VanillaIngredientSerializer.INSTANCE);
        ready = true;
    }
}
