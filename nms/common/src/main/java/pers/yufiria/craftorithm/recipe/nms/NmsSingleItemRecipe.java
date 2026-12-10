package pers.yufiria.craftorithm.recipe.nms;

import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.recipe.worldcondition.WorldConditionHandler;

/**
 * 单槽配方的通用实现：熔炉、烟熏、高炉、营火、切石
 * <p>
 * 版本实现直接调用 {@link #matchesNms(Object, World)}，先判空与世界条件再镜像物品，并把 canCraft 后置到匹配成功后执行
 */
public interface NmsSingleItemRecipe<NmsItem> extends NmsRecipe<ItemStack> {

    /**
     * 配方的输入材料，由版本侧的字段提供
     */
    RecipeChoice ingredientChoice();

    boolean isItemEmpty(NmsItem item);

    ItemStack mirrorItem(NmsItem item);

    default boolean matchesNms(NmsItem input, World world) {
        if (isItemEmpty(input)) {
            return false;
        }
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey(), world)) {
            return false;
        }
        ItemStack bukkitInput = mirrorItem(input);
        if (!ingredientChoice().test(bukkitInput)) {
            return false;
        }
        return ItemManager.INSTANCE.canCraft(new ItemStack[]{bukkitInput}, recipeKey());
    }

    @Override
    default boolean matches(ItemStack input, World world) {
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey(), world)) {
            return false;
        }
        if (!ingredientChoice().test(input)) {
            return false;
        }
        return ItemManager.INSTANCE.canCraft(new ItemStack[]{input}, recipeKey());
    }

}
