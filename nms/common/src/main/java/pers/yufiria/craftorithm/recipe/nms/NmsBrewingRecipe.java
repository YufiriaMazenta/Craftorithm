package pers.yufiria.craftorithm.recipe.nms;

import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.recipe.nms.input.BukkitBrewingInput;
import pers.yufiria.craftorithm.recipe.worldcondition.WorldConditionHandler;

/**
 * 酿造配方的通用实现：药水槽与材料槽都要匹配
 * <p>
 * 版本实现直接调用 {@link #matchesNms(Object, Object, World)}，先判空与世界条件，再先测高区分度的材料槽后测药水槽，最后执行 canCraft
 */
public interface NmsBrewingRecipe<NmsItem> extends NmsRecipe<BukkitBrewingInput> {

    /**
     * 药水槽的材料，由版本侧的字段提供
     */
    RecipeChoice inputChoice();

    /**
     * 材料槽的材料，由版本侧的字段提供
     */
    RecipeChoice reagentChoice();

    boolean isItemEmpty(NmsItem item);

    ItemStack mirrorItem(NmsItem item);

    default boolean matchesNms(NmsItem nmsInput, NmsItem nmsReagent, World world) {
        if (isItemEmpty(nmsInput) || isItemEmpty(nmsReagent)) {
            return false;
        }
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey(), world)) {
            return false;
        }
        ItemStack bukkitReagent = mirrorItem(nmsReagent);
        if (!reagentChoice().test(bukkitReagent)) {
            return false;
        }
        ItemStack bukkitInput = mirrorItem(nmsInput);
        if (!inputChoice().test(bukkitInput)) {
            return false;
        }
        return ItemManager.INSTANCE.canCraft(new ItemStack[]{bukkitInput, bukkitReagent}, recipeKey());
    }

    @Override
    default boolean matches(BukkitBrewingInput brewingInput, World world) {
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey(), world)) {
            return false;
        }
        ItemStack reagent = brewingInput.reagent();
        if (!reagentChoice().test(reagent)) {
            return false;
        }
        ItemStack input = brewingInput.input();
        if (!inputChoice().test(input)) {
            return false;
        }
        return ItemManager.INSTANCE.canCraft(new ItemStack[]{input, reagent}, recipeKey());
    }

}
