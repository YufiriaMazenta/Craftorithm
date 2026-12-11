package pers.yufiria.craftorithm.recipe.listener;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.resultprocessor.ResultProcessorManager;

/**
 * 配方产物后处理入口：刷新自定义物品组件，再执行该配方的结果处理器链。
 */
public final class RecipeResultHelper {

    public static void applyResultProcessing(
        @Nullable NamespacedKey recipeKey,
        @Nullable ItemStack source,
        @Nullable ItemStack result,
        @Nullable Player player
    ) {
        if (result == null) {
            return;
        }
        ItemManager.INSTANCE.refreshItem(result, player);
        if (recipeKey == null) {
            return;
        }
        ResultProcessorManager.INSTANCE.getRecipeProcessors(recipeKey)
            .ifPresent(processors -> processors.processItem(source, result, player));
    }

}
