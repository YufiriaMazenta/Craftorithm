package pers.yufiria.craftorithm.recipe.nms;

import crypticlib.MinecraftVersion;
import org.bukkit.World;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.recipe.nms.input.BukkitCraftingInput;
import pers.yufiria.craftorithm.recipe.worldcondition.WorldConditionHandler;

/**
 * 有序配方的通用实现
 * <p>
 * 1.21+ 版本直接调用 {@link #matchesSince1_21(Object, World)}，1.20.x 版本直接调用 {@link #matchesBefore1_21(Object, World)}
 */
public interface NmsShapedRecipe<Input> extends NmsCraftingRecipe<Input> {

    /**
     * 配方的形状与材料，由版本侧的字段提供
     */
    CustomShapedRecipePattern customPattern();

    /**
     * 1.21+ 热路径入口：零前置转换，维度/数量/世界条件/位掩码快筛 + 惰性镜像 + canCraft 后置
     */
    default boolean matchesSince1_21(Input input, World world) {
        return customPattern().matchesSince1_21(input, world, recipeKey(), this);
    }

    /**
     * 1.20 ~ 1.20.5 热路径入口：零前置转换，数量/世界条件/滑动位掩码快筛 + 惰性镜像 + canCraft 后置
     */
    default boolean matchesBefore1_21(Input input, World world) {
        return customPattern().matchesBefore1_21(input, world, recipeKey(), this);
    }

    @Override
    default boolean matches(BukkitCraftingInput craftingInput, World world) {
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey(), world)) {
            return false;
        }
        boolean matched;
        if (MinecraftVersion.current().afterOrEquals(MinecraftVersion.V1_21)) {
            matched = customPattern().matchesSince1_21(craftingInput.items(), craftingInput.width(), craftingInput.height(), craftingInput.ingredientCount());
        } else {
            matched = customPattern().matchesBefore1_21(craftingInput.items(), craftingInput.width(), craftingInput.height());
        }
        return matched && ItemManager.INSTANCE.canCraft(craftingInput.items(), recipeKey());
    }

}
