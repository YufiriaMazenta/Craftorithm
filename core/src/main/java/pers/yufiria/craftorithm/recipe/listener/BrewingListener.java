package pers.yufiria.craftorithm.recipe.listener;

import crypticlib.MinecraftVersion;
import crypticlib.listener.EventListener;
import crypticlib.util.ItemHelper;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.ItemStack;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.recipe.BrewingRecipe;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.register.BrewingRecipeRegistrar;
import pers.yufiria.craftorithm.recipe.worldcondition.WorldConditionHandler;

import java.util.List;

@EventListener
public enum BrewingListener implements Listener {

    INSTANCE;

    final boolean shouldRebuildResult;
    private final boolean checkWorldConditionInListener;

    BrewingListener() {
        MinecraftVersion currentVersion = MinecraftVersion.current();
        shouldRebuildResult = currentVersion.afterOrEquals(MinecraftVersion.V26_1) && currentVersion.before(MinecraftVersion.V26_3);
        checkWorldConditionInListener = currentVersion.before(MinecraftVersion.V26_3);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void rebuildBrewResult(BrewEvent event) {
        if (!shouldRebuildResult || BrewingRecipeRegistrar.INSTANCE.isEmpty()) {
            return;
        }
        //因为paper在26.1开始, PotionBrewing.mix方法必须有原材料有药水组件才能使用,所以需要自行匹配
        BrewerInventory brewerInventory = event.getContents();
        ItemStack ingredient = brewerInventory.getIngredient();
        BrewingRecipeRegistrar.ReagentCandidates candidates = BrewingRecipeRegistrar.INSTANCE.resolveCandidates(ingredient);
        if (candidates == null || candidates.isEmpty()) {
            return;
        }
        List<ItemStack> results = event.getResults();
        for (int i = 0; i < 3; i++) {
            ItemStack input = brewerInventory.getItem(i);
            if (ItemHelper.isAir(input)) {
                continue;
            }
            BrewingRecipe matched = candidates.matchInput(input, ingredient);
            if (matched != null) {
                results.set(i, matched.getResult());
            }
        }
    }

    /**
     * 刷新酿造的结果
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void processResult(BrewEvent event) {
        if (!RecipeManager.INSTANCE.supportBrewingRecipe()) {
            //如果服务器根本不支持酿造配方,那么也就没有必要处理酿造的结果
            return;
        }
        List<ItemStack> results = event.getResults();
        int size = results.size();
        if (size == 0) {
            return;
        }
        BrewerInventory brewerInventory = event.getContents();
        ItemStack ingredient = brewerInventory.getIngredient();
        BrewingRecipeRegistrar.ReagentCandidates candidates = BrewingRecipeRegistrar.INSTANCE.resolveCandidates(ingredient);
        boolean hasCandidates = candidates != null && !candidates.isEmpty();
        World world = null;

        for (int i = 0; i < size; i++) {
            ItemStack input = brewerInventory.getItem(i);
            if (input == null) {
                continue;
            }
            BrewingRecipe matched = hasCandidates ? candidates.matchInput(input, ingredient) : null;
            NamespacedKey recipeKey = matched != null ? matched.getKey() : null;

            // 检查物品是否能用于酿造
            // 由于spigot和paper都没有办法获取到原版的酿造配方key，只有匹配所有配方的拦截规则才能拦截原版配方
            if (!ItemManager.INSTANCE.canCraft(new ItemStack[]{input, ingredient}, recipeKey)) {
                results.set(i, input.clone());
                continue;
            }

            if (recipeKey != null) {
                if (checkWorldConditionInListener) {
                    //因为26.3开始，世界条件在nms层处理，所以只处理早期版本的相关逻辑
                    if (world == null) {
                        world = event.getBlock().getWorld();
                    }
                    if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey, world)) {
                        results.set(i, input.clone());
                        continue;
                    }
                }

                // 事件列表可能由其他插件（或服务端）填入同一引用；处理器必须逐槽独立运行。
                ItemStack originalResult = results.get(i);
                ItemStack result = originalResult == null ? null : originalResult.clone();
                RecipeResultHelper.applyResultProcessing(recipeKey, input, result, null);
                results.set(i, result);
            }
        }
    }

}
