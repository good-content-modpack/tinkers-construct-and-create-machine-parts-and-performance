package com.goodcontent.machineparts.integration.emi;

import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

/** Plans a bounded all-slots mesh batch. The vanilla menu/EMI still move the actual items. */
public final class MeshFillPlan {
    @FunctionalInterface public interface Capacity { int limit(int target, ItemStack source); }
    private record Stock(ItemStack prototype, long count) {}
    private MeshFillPlan() {}

    public static List<ItemStack> plan(List<ItemStack> offered, int requested, int slots, Capacity capacity) {
        if (requested <= 0 || slots != 9) return null;
        var stock = new ArrayList<Stock>();
        long total = 0;
        for (var stack : offered) {
            if (stack.isEmpty()) continue;
            total += stack.getCount();
            int match = 0;
            while (match < stock.size() && (!ItemStack.isSameItemSameTags(stock.get(match).prototype, stack)
                || !stock.get(match).prototype.areCapsCompatible(stack))) match++;
            if (match == stock.size()) stock.add(new Stock(stack, stack.getCount()));
            else {
                var old = stock.get(match);
                stock.set(match, new Stock(old.prototype, old.count + stack.getCount()));
            }
        }
        int maximum = (int) Math.min(Math.min(requested, 64), total / slots);
        int[][] limits = new int[slots][stock.size()];
        for (int target = 0; target < slots; target++) for (int source = 0; source < stock.size(); source++)
            limits[target][source] = capacity.limit(target, stock.get(source).prototype);
        int[] choice = new int[slots];
        for (int amount = maximum; amount >= 1; amount--) {
            long[] remaining = stock.stream().mapToLong(Stock::count).toArray();
            if (!choose(0, amount, limits, remaining, choice, new int[]{4096})) continue;
            var result = new ArrayList<ItemStack>(slots);
            for (int source : choice) result.add(stock.get(source).prototype.copyWithCount(amount));
            return result;
        }
        return null;
    }

    private static boolean choose(int slot, int amount, int[][] limits, long[] remaining, int[] choice, int[] budget) {
        if (slot == choice.length) return true;
        if (--budget[0] < 0) return false;
        for (int source = 0; source < remaining.length && budget[0] >= 0; source++) {
            if (limits[slot][source] < amount || remaining[source] < amount) continue;
            remaining[source] -= amount;
            choice[slot] = source;
            if (choose(slot + 1, amount, limits, remaining, choice, budget)) return true;
            remaining[source] += amount;
        }
        return false;
    }
}
