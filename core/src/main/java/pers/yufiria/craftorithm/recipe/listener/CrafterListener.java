package pers.yufiria.craftorithm.recipe.listener;

import crypticlib.listener.EventListener;
import crypticlib.util.ItemHelper;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import pers.yufiria.craftorithm.recipe.RecipeManager;

@EventListener
public enum CrafterListener implements Listener {

    INSTANCE;

    @EventHandler(priority = EventPriority.MONITOR)
    public void processResult(CrafterCraftEvent event) {
        if (event.isCancelled()) {
            return;
        }
        ItemStack result = event.getResult();
        if (ItemHelper.isAir(result))
            return;
        Recipe recipe = event.getRecipe();
        NamespacedKey recipeKey = RecipeManager.INSTANCE.getRecipeKey(recipe);
        // 因为合成器没有什么比较方便的方法获取材料物品，这里暂时不做拦截材料相关逻辑，所以只有Craftorithm的配方才能拦截被限制的配方
        RecipeResultHelper.applyResultProcessing(recipeKey, null, result, null);
        event.setResult(result);
    }

}
