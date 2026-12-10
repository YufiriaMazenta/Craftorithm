package pers.yufiria.craftorithm.recipe.nms;

import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.recipe.nms.input.BukkitSmithingInput;
import pers.yufiria.craftorithm.recipe.worldcondition.WorldConditionHandler;

/**
 * 锻造配方的通用实现：零 Optional 包装、先判空槽位再逐槽惰性镜像、canCraft 后置
 */
public interface NmsSmithingRecipe<NmsItem> extends NmsRecipe<BukkitSmithingInput> {

    /**
     * 模板槽位的材料，可以为空
     */
    @Nullable RecipeChoice templateChoice();

    /**
     * 基础槽位的材料，可以为空
     */
    @Nullable RecipeChoice baseChoice();

    /**
     * 追加槽位的材料，可以为空
     */
    @Nullable RecipeChoice additionChoice();

    boolean isItemEmpty(NmsItem item);

    ItemStack mirrorItem(NmsItem item);

    /**
     * 1.20.1 ~ 1.21 单槽可放入性检测（空值安全，避免可选槽位为 null 时 NPE）
     */
    default boolean matchesSingleSlot(@Nullable RecipeChoice choice, NmsItem item) {
        return choice != null && !isItemEmpty(item) && choice.test(mirrorItem(item));
    }

    /**
     * 锻造配方热路径入口：先检查三槽空/非空一致性与世界条件，再逐槽惰性镜像，全部匹配后再执行 canCraft
     */
    default boolean matchesNms(NmsItem nmsTemplate, NmsItem nmsBase, NmsItem nmsAddition, World world) {
        RecipeChoice template = templateChoice();
        if ((template == null) != isItemEmpty(nmsTemplate)) {
            return false;
        }
        RecipeChoice base = baseChoice();
        if ((base == null) != isItemEmpty(nmsBase)) {
            return false;
        }
        RecipeChoice addition = additionChoice();
        if ((addition == null) != isItemEmpty(nmsAddition)) {
            return false;
        }
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey(), world)) {
            return false;
        }
        ItemStack bukkitTemplate = null;
        if (template != null) {
            bukkitTemplate = mirrorItem(nmsTemplate);
            if (!template.test(bukkitTemplate)) {
                return false;
            }
        }
        ItemStack bukkitBase = null;
        if (base != null) {
            bukkitBase = mirrorItem(nmsBase);
            if (!base.test(bukkitBase)) {
                return false;
            }
        }
        ItemStack bukkitAddition = null;
        if (addition != null) {
            bukkitAddition = mirrorItem(nmsAddition);
            if (!addition.test(bukkitAddition)) {
                return false;
            }
        }
        return ItemManager.INSTANCE.canCraft(new ItemStack[]{bukkitTemplate, bukkitBase, bukkitAddition}, recipeKey());
    }

    @Override
    default boolean matches(BukkitSmithingInput smithingInput, World world) {
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey(), world)) {
            return false;
        }
        ItemStack template = smithingInput.template();
        ItemStack base = smithingInput.base();
        ItemStack addition = smithingInput.addition();
        if (!NmsRecipeMatchUtils.testChoice(templateChoice(), template)
            || !NmsRecipeMatchUtils.testChoice(baseChoice(), base)
            || !NmsRecipeMatchUtils.testChoice(additionChoice(), addition)) {
            return false;
        }
        return ItemManager.INSTANCE.canCraft(new ItemStack[]{template, base, addition}, recipeKey());
    }

}
