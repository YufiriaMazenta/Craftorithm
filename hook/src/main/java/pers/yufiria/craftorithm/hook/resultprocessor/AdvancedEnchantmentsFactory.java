package pers.yufiria.craftorithm.hook.resultprocessor;

import net.advancedplugins.ae.api.AEAPI;
import org.bukkit.inventory.ItemStack;
import pers.yufiria.craftorithm.hook.AdvancedEnchantmentsHook;
import pers.yufiria.craftorithm.resultprocessor.ComponentProcessorFactory;
import pers.yufiria.craftorithm.resultprocessor.ResultProcessor;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorContext;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorRegistrar;
import pers.yufiria.craftorithm.resultprocessor.behavior.Behaviors;

import java.util.HashMap;

public enum AdvancedEnchantmentsFactory implements ComponentProcessorFactory {

    INSTANCE;

    @Override
    public String componentName() {
        return AdvancedEnchantmentsHook.RULE_NAME;
    }

    @Override
    public void declareBehaviors(BehaviorRegistrar registrar) {
        registrar.behavior(Behaviors.COPY_FROM_SOURCE, (context, data) -> copyFromSource(context))
            .behavior(Behaviors.MERGE_SOURCE, (context, data) -> mergeSource(context))
            .behavior(Behaviors.REMOVE, (context, data) -> remove(context));
    }

    private ResultProcessor copyFromSource(BehaviorContext context) {
        return context.requireSource((sourceItem, resultItem, player) -> {
            HashMap<String, Integer> sourceEnchantments = AEAPI.getEnchantmentsOnItem(sourceItem.snapshot());
            if (sourceEnchantments.isEmpty()) return;
            ItemStack working = resultItem.snapshot();
            sourceEnchantments.forEach((key, level) -> AEAPI.applyEnchant(key, level, working));
            resultItem.setMeta(working.getItemMeta());
        });
    }

    private ResultProcessor mergeSource(BehaviorContext context) {
        return context.requireSource((sourceItem, resultItem, player) -> {
            HashMap<String, Integer> sourceEnchantments = AEAPI.getEnchantmentsOnItem(sourceItem.snapshot());
            if (sourceEnchantments.isEmpty()) return;
            ItemStack working = resultItem.snapshot();
            HashMap<String, Integer> resultEnchantments = AEAPI.getEnchantmentsOnItem(working);
            sourceEnchantments.forEach((key, level) -> {
                Integer resultLevel = resultEnchantments.get(key);
                if (resultLevel == null || level > resultLevel) {
                    AEAPI.applyEnchant(key, level, working);
                }
            });
            resultItem.setMeta(working.getItemMeta());
        });
    }

    private ResultProcessor remove(BehaviorContext context) {
        return context.processor((sourceItem, resultItem, player) -> {
            // AE API 没有 removeEnchant 方法，使用 level=0 来移除
            ItemStack working = resultItem.snapshot();
            HashMap<String, Integer> enchants = AEAPI.getEnchantmentsOnItem(working);
            if (enchants.isEmpty()) return;
            enchants.keySet().forEach(key -> AEAPI.applyEnchant(key, 0, working));
            resultItem.setMeta(working.getItemMeta());
        });
    }

}
