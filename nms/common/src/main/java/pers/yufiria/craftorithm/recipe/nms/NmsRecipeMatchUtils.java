package pers.yufiria.craftorithm.recipe.nms;

import crypticlib.util.ItemHelper;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * NMS 层通用的低分配配方匹配与材料转换辅助方法
 */
public final class NmsRecipeMatchUtils {

    private NmsRecipeMatchUtils() {
    }

    /**
     * 无 Optional / Lambda 分配的材料槽位测试
     */
    public static boolean testChoice(@Nullable RecipeChoice choice, @Nullable ItemStack item) {
        if (choice == null) {
            return ItemHelper.isAir(item);
        }
        return !ItemHelper.isAir(item) && choice.test(item);
    }

    /**
     * 无序配方的二分图匹配: 针对常见的小数量(0/1/2)与 <=64 槽位使用位掩码与快速失败，避免二维数组与内层循环分配
     */
    public static boolean matchShapeless(ItemStack[] items, List<RecipeChoice> choices) {
        int n = items.length;
        if (n != choices.size()) {
            return false;
        }
        if (n == 0) {
            return true;
        }
        if (n == 1) {
            return choices.get(0).test(items[0]);
        }
        if (n == 2) {
            RecipeChoice c0 = choices.get(0);
            RecipeChoice c1 = choices.get(1);
            ItemStack i0 = items[0];
            ItemStack i1 = items[1];
            return (c0.test(i0) && c1.test(i1)) || (c0.test(i1) && c1.test(i0));
        }
        if (n > 64) {
            return IngredientUtils.matchItemsToChoices(Arrays.asList(items), choices);
        }

        long[] adj = new long[n];
        int[] assignedItem = new int[n];
        Arrays.fill(assignedItem, -1);
        long usedChoices = 0L;
        long[] visitedRef = null;

        for (int itemIdx = 0; itemIdx < n; itemIdx++) {
            ItemStack item = items[itemIdx];
            long mask = 0L;
            for (int choiceIdx = 0; choiceIdx < n; choiceIdx++) {
                if (choices.get(choiceIdx).test(item)) {
                    mask |= (1L << choiceIdx);
                }
            }
            if (mask == 0L) {
                return false;
            }
            adj[itemIdx] = mask;

            // 优先贪心分配空闲材料槽，避免进入 DFS
            long freeMask = mask & ~usedChoices;
            if (freeMask != 0L) {
                int freeChoice = Long.numberOfTrailingZeros(freeMask);
                assignedItem[freeChoice] = itemIdx;
                usedChoices |= (1L << freeChoice);
            } else {
                if (visitedRef == null) {
                    visitedRef = new long[1];
                } else {
                    visitedRef[0] = 0L;
                }
                int newlyOccupied = augmentBitmask(itemIdx, adj, assignedItem, visitedRef);
                if (newlyOccupied < 0) {
                    return false;
                }
                usedChoices |= (1L << newlyOccupied);
            }
        }
        return true;
    }

    private static int augmentBitmask(int itemIdx, long[] adj, int[] assignedItem, long[] visitedRef) {
        long candidates = adj[itemIdx] & ~visitedRef[0];
        while (candidates != 0L) {
            int choiceIdx = Long.numberOfTrailingZeros(candidates);
            long bit = 1L << choiceIdx;
            candidates &= ~bit;
            visitedRef[0] |= bit;

            int prevItem = assignedItem[choiceIdx];
            if (prevItem < 0) {
                assignedItem[choiceIdx] = itemIdx;
                return choiceIdx;
            }
            int newlyOccupied = augmentBitmask(prevItem, adj, assignedItem, visitedRef);
            if (newlyOccupied >= 0) {
                assignedItem[choiceIdx] = itemIdx;
                return newlyOccupied;
            }
        }
        return -1;
    }

    /**
     * 立即把 Bukkit 字符材料表转换为 NMS 材料表（每个字符只转换一次，替代 Guava 惰性 Maps.transformValues）
     */
    public static <T> Map<Character, T> buildNmsIngredientMap(
        Map<Character, RecipeChoice> choiceMap,
        Function<RecipeChoice, T> converter
    ) {
        Map<Character, T> result = HashMap.newHashMap(choiceMap.size());
        for (Map.Entry<Character, RecipeChoice> entry : choiceMap.entrySet()) {
            RecipeChoice choice = entry.getValue();
            if (choice != null) {
                result.put(entry.getKey(), converter.apply(choice));
            }
        }
        return result;
    }

}
