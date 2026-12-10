package pers.yufiria.craftorithm.recipe.nms;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import pers.yufiria.craftorithm.recipe.nms.input.BukkitCraftingInput;
import pers.yufiria.craftorithm.recipe.remainder.RemainderManager;
import pers.yufiria.craftorithm.recipe.remainder.RemainderRule;

import java.util.ArrayList;
import java.util.List;

/**
 * 工作台合成配方的通用接口：各版本实现只需提供轻量级 NMS 槽位访问方法，
 * 匹配与剩余物逻辑全部由 {@code nms/common} 在零无谓分配下统一执行
 */
public interface NmsCraftingRecipe<NmsInput> extends NmsRecipe<BukkitCraftingInput> {

    @FunctionalInterface
    interface SlotItemConsumer {
        void accept(int slot, ItemStack item);
    }

    int inputWidth(NmsInput nmsInput);

    int inputHeight(NmsInput nmsInput);

    int inputSize(NmsInput nmsInput);

    default int inputIngredientCount(NmsInput nmsInput) {
        int count = 0;
        for (int slot = 0, size = inputSize(nmsInput); slot < size; slot++) {
            if (!isInputSlotEmpty(nmsInput, slot)) {
                count++;
            }
        }
        return count;
    }

    boolean isInputSlotEmpty(NmsInput nmsInput, int slot);

    ItemStack mirrorInputSlot(NmsInput nmsInput, int slot);

    /**
     * 把 NMS 合成格逐格转换为 Bukkit 合成格（行优先展开，仅在需要完整 Bukkit 输入时使用）
     */
    default BukkitCraftingInput toBukkitCraftingInput(NmsInput nmsInput) {
        int size = inputSize(nmsInput);
        List<ItemStack> items = new ArrayList<>(size);
        for (int slot = 0; slot < size; slot++) {
            items.add(mirrorInputSlot(nmsInput, slot));
        }
        return new BukkitCraftingInput(items, inputWidth(nmsInput), inputHeight(nmsInput), inputIngredientCount(nmsInput));
    }

    /**
     * 把配方配置中的剩余物逐槽应用到版本实现提供的列表
     * <p>
     * 没有配置规则时直接返回，不触发任何 NMS→Bukkit 镜像转换；没有匹配规则的槽位不回调 setter，保留原版剩余物
     */
    default void applyRemainders(NmsInput nmsInput, SlotItemConsumer setter) {
        List<RemainderRule> rules = RemainderManager.INSTANCE.getRules(recipeKey());
        if (rules.isEmpty()) {
            return;
        }
        int size = inputSize(nmsInput);
        for (int slot = 0; slot < size; slot++) {
            if (isInputSlotEmpty(nmsInput, slot)) {
                continue;
            }
            ItemStack item = mirrorInputSlot(nmsInput, slot);
            for (int i = 0, ruleCount = rules.size(); i < ruleCount; i++) {
                RemainderRule rule = rules.get(i);
                if (rule.matches(item)) {
                    setter.accept(slot, rule.action().createRemainder(item));
                    break;
                }
            }
        }
    }

    /**
     * 供没有原生默认剩余物辅助方法的旧版本(1.20-1.20.5)使用：单次遍历同时处理默认与自定义剩余物，每个非空槽位最多镜像一次
     */
    default void applyDefaultAndCustomRemainders(NmsInput nmsInput, SlotItemConsumer setter) {
        List<RemainderRule> rules = RemainderManager.INSTANCE.getRules(recipeKey());
        boolean hasRules = !rules.isEmpty();
        int size = inputSize(nmsInput);
        for (int slot = 0; slot < size; slot++) {
            if (isInputSlotEmpty(nmsInput, slot)) {
                continue;
            }
            ItemStack item = mirrorInputSlot(nmsInput, slot);
            boolean overridden = false;
            if (hasRules) {
                for (int i = 0, ruleCount = rules.size(); i < ruleCount; i++) {
                    RemainderRule rule = rules.get(i);
                    if (rule.matches(item)) {
                        setter.accept(slot, rule.action().createRemainder(item));
                        overridden = true;
                        break;
                    }
                }
            }
            if (!overridden) {
                Material remainderMaterial = item.getType().getCraftingRemainingItem();
                if (remainderMaterial != null && !remainderMaterial.isAir()) {
                    setter.accept(slot, new ItemStack(remainderMaterial));
                }
            }
        }
    }

}
