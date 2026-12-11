package pers.yufiria.craftorithm.recipe.listener;

import crypticlib.listener.EventListener;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.util.EventUtils;

@EventListener
public enum CraftingListener implements Listener {

    INSTANCE;

    /**
     * 材料限制对所有命名空间生效。
     * 原版配方不经过本插件的 NMS 配方类，只在这里拦。
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void processResult(PrepareItemCraftEvent event) {
        Recipe recipe = event.getRecipe();
        if (recipe == null) {
            return;
        }
        NamespacedKey recipeKey = RecipeManager.INSTANCE.getRecipeKey(recipe);
        CraftingInventory inventory = event.getInventory();
        // 拦截指定材料用于合成，这里主要是拦截其他插件和原版的配方
        // 拿不到key(非Keyed配方)时传null: 规则层把null当作"未知配方", 只应用匹配所有配方的规则
        if (!ItemManager.INSTANCE.canCraft(inventory.getMatrix(), recipeKey)) {
            inventory.setResult(null);
            return;
        }
        if (recipeKey == null) {
            return;
        }
        if (recipeKey.getNamespace().equals(RecipeManager.INSTANCE.PLUGIN_RECIPE_NAMESPACE)) {
            processResultItem(event, recipe.getResult(), recipeKey);
        }
    }

    private void processResultItem(PrepareItemCraftEvent event, ItemStack item, NamespacedKey recipeKey) {
        ItemStack result = item.clone();
        // 工作台配方没有sourceItem
        RecipeResultHelper.applyResultProcessing(recipeKey, null, result, EventUtils.getViewerOrNull(event));
        event.getInventory().setResult(result);
    }

}
