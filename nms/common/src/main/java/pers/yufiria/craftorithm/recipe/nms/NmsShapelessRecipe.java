package pers.yufiria.craftorithm.recipe.nms;

import crypticlib.util.ItemHelper;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.recipe.nms.input.BukkitCraftingInput;
import pers.yufiria.craftorithm.recipe.worldcondition.WorldConditionHandler;

import java.util.List;

/**
 * 无序配方的通用接口
 * <p>
 * 版本实现直接调用 {@link #matchesNms(Object, World)}，先做 O(1) 数量与世界条件快筛，再按需镜像非空槽位并后置 canCraft
 */
public interface NmsShapelessRecipe<NmsInput> extends NmsCraftingRecipe<NmsInput> {

    /**
     * 配方材料，由版本侧的字段提供
     */
    List<RecipeChoice> customIngredients();

    /**
     * 无序配方热路径入口：直接基于 NMS 输入做数量快筛与非空槽位镜像
     */
    default boolean matchesNms(NmsInput input, World world) {
        List<RecipeChoice> ingredients = customIngredients();
        int required = ingredients.size();
        if (inputIngredientCount(input) != required) {
            return false;
        }
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey(), world)) {
            return false;
        }
        if (required == 0) {
            return true;
        }
        int size = inputSize(input);
        if (required == 1) {
            for (int slot = 0; slot < size; slot++) {
                if (!isInputSlotEmpty(input, slot)) {
                    ItemStack single = mirrorInputSlot(input, slot);
                    return ingredients.get(0).test(single)
                        && ItemManager.INSTANCE.canCraft(new ItemStack[]{single}, recipeKey());
                }
            }
            return false;
        }

        ItemStack[] nonEmptyItems = new ItemStack[required];
        int filled = 0;
        for (int slot = 0; slot < size; slot++) {
            if (!isInputSlotEmpty(input, slot)) {
                if (filled >= required) {
                    return false;
                }
                nonEmptyItems[filled++] = mirrorInputSlot(input, slot);
            }
        }
        if (filled != required) {
            return false;
        }
        if (!NmsRecipeMatchUtils.matchShapeless(nonEmptyItems, ingredients)) {
            return false;
        }
        return ItemManager.INSTANCE.canCraft(nonEmptyItems, recipeKey());
    }

    @Override
    default boolean matches(BukkitCraftingInput craftingInput, World world) {
        List<RecipeChoice> ingredients = customIngredients();
        int required = ingredients.size();
        if (craftingInput.ingredientCount() != required) {
            return false;
        }
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey(), world)) {
            return false;
        }
        if (required == 0) {
            return true;
        }
        List<ItemStack> bukkitInputItems = craftingInput.items();
        ItemStack[] inputItems = new ItemStack[required];
        int filled = 0;
        for (int i = 0, size = bukkitInputItems.size(); i < size; i++) {
            ItemStack item = bukkitInputItems.get(i);
            if (!ItemHelper.isAir(item)) {
                if (filled >= required) {
                    return false;
                }
                inputItems[filled++] = item;
            }
        }
        if (filled != required) {
            return false;
        }
        if (!NmsRecipeMatchUtils.matchShapeless(inputItems, ingredients)) {
            return false;
        }
        return ItemManager.INSTANCE.canCraft(inputItems, recipeKey());
    }

}
