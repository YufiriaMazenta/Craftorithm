package pers.yufiria.craftorithm.recipe.listener;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.resultprocessor.ResultProcessorManager;
import pers.yufiria.craftorithm.resultprocessor.ResultProcessors;

import java.util.Optional;

/**
 * 统一的配方产物后处理入口：刷新自定义物品动态组件 + 执行结果处理器链，
 * 消除各工位监听器（工作台/烧炼/锻造/切石/酿造/合成器/铁砧）间的重复样板。
 */
public final class RecipeResultHelper {

    private RecipeResultHelper() {
    }

    public static void applyResultProcessing(
        @Nullable NamespacedKey recipeKey,
        @Nullable ItemStack source,
        @Nullable ItemStack result,
        @Nullable Player player
    ) {
        if (result == null) {
            return;
        }
        if (result.hasItemMeta()) {
            ItemManager.INSTANCE.refreshItem(result, player);
        }
        if (recipeKey == null) {
            return;
        }
        Optional<ResultProcessors> processors = ResultProcessorManager.INSTANCE.getRecipeProcessors(recipeKey);
        if (processors.isPresent()) {
            processors.get().processItem(source, result, player);
        }
    }

}
