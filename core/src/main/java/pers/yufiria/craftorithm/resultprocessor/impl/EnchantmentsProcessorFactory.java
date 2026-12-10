package pers.yufiria.craftorithm.resultprocessor.impl;

import crypticlib.CrypticLib;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.resultprocessor.ComponentProcessorFactory;
import pers.yufiria.craftorithm.resultprocessor.ResultProcessor;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorContext;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorRegistrar;
import pers.yufiria.craftorithm.resultprocessor.behavior.Behaviors;
import pers.yufiria.craftorithm.resultprocessor.value.ValueProvider;
import pers.yufiria.craftorithm.resultprocessor.value.ValueProviders;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public enum EnchantmentsProcessorFactory implements ComponentProcessorFactory {

    INSTANCE;

    public static final String COMPONENT_NAME = "enchantments";
    private static final EnchantmentEntry[] EMPTY_ENTRIES = new EnchantmentEntry[0];
    private static final Enchantment[] EMPTY_ENCHANTMENTS = new Enchantment[0];

    @Override
    public String componentName() {
        return COMPONENT_NAME;
    }

    @Override
    public void declareBehaviors(BehaviorRegistrar registrar) {
        registrar.behavior(Behaviors.COPY_FROM_SOURCE, (context, data) -> copyFromSource(context))
            .behavior(Behaviors.ADD, this::add)
            .behavior(Behaviors.SET, this::set)
            .behavior(Behaviors.MERGE_SOURCE, (context, data) -> mergeSource(context))
            .behavior(Behaviors.REMOVE, this::remove);
    }

    /**
     * 复制时源等级不低于结果等级就覆盖（结果等级更高才保留）
     */
    private ResultProcessor copyFromSource(BehaviorContext context) {
        return context.requireSource((sourceItem, resultItem, player) -> {
            ItemMeta sourceMeta = sourceItem.meta();
            if (sourceMeta == null || !sourceMeta.hasEnchants()) {
                return;
            }
            Map<Enchantment, Integer> sourceEnchants = sourceMeta.getEnchants();
            resultItem.edit(resultMeta -> {
                for (Map.Entry<Enchantment, Integer> entry : sourceEnchants.entrySet()) {
                    Enchantment enchant = entry.getKey();
                    int level = entry.getValue();
                    if (resultMeta.hasEnchant(enchant)) {
                        if (resultMeta.getEnchantLevel(enchant) > level) {
                            continue;
                        }
                        resultMeta.removeEnchant(enchant);
                    }
                    resultMeta.addEnchant(enchant, level, true);
                }
            });
        });
    }

    /**
     * 合并时仅源等级严格更高才覆盖（等级相同保留结果）
     */
    private ResultProcessor mergeSource(BehaviorContext context) {
        return context.requireSource((sourceItem, resultItem, player) -> {
            ItemMeta sourceMeta = sourceItem.meta();
            if (sourceMeta == null || !sourceMeta.hasEnchants()) {
                return;
            }
            Map<Enchantment, Integer> sourceEnchants = sourceMeta.getEnchants();
            resultItem.edit(resultMeta -> {
                for (Map.Entry<Enchantment, Integer> entry : sourceEnchants.entrySet()) {
                    Enchantment enchant = entry.getKey();
                    int level = entry.getValue();
                    if (resultMeta.hasEnchant(enchant)) {
                        if (resultMeta.getEnchantLevel(enchant) >= level) {
                            continue;
                        }
                        resultMeta.removeEnchant(enchant);
                    }
                    resultMeta.addEnchant(enchant, level, true);
                }
            });
        });
    }

    private ResultProcessor add(BehaviorContext context, @Nullable ConfigurationSection data) {
        EnchantmentEntry[] enchants = parseEnchantments(data);
        return context.processor((sourceItem, resultItem, player) -> {
            if (enchants.length == 0) {
                return;
            }
            resultItem.edit(resultMeta -> {
                for (int i = 0; i < enchants.length; i++) {
                    EnchantmentEntry entry = enchants[i];
                    Integer level = entry.level().resolve(player, sourceItem, resultItem);
                    if (level == null) {
                        //脚本求值失败: 只跳过这一条附魔, 其余照常写入
                        continue;
                    }
                    resultMeta.addEnchant(entry.enchantment(), level, true);
                }
            });
        });
    }

    /**
     * 清空结果物品的全部附魔后写入
     */
    private ResultProcessor set(BehaviorContext context, @Nullable ConfigurationSection data) {
        EnchantmentEntry[] enchants = parseEnchantments(data);
        return context.processor((sourceItem, resultItem, player) ->
            resultItem.edit(resultMeta -> {
                if (resultMeta.hasEnchants()) {
                    for (Enchantment enchantment : List.copyOf(resultMeta.getEnchants().keySet())) {
                        resultMeta.removeEnchant(enchantment);
                    }
                }
                for (int i = 0; i < enchants.length; i++) {
                    EnchantmentEntry entry = enchants[i];
                    Integer level = entry.level().resolve(player, sourceItem, resultItem);
                    if (level == null) {
                        continue;
                    }
                    resultMeta.addEnchant(entry.enchantment(), level, true);
                }
            })
        );
    }

    private ResultProcessor remove(BehaviorContext context, @Nullable ConfigurationSection data) {
        Enchantment[] targets = parseRemoveTargets(data);
        return context.processor((sourceItem, resultItem, player) ->
            resultItem.edit(resultMeta -> {
                if (!resultMeta.hasEnchants()) {
                    return;
                }
                if (targets == null) {
                    for (Enchantment enchantment : List.copyOf(resultMeta.getEnchants().keySet())) {
                        resultMeta.removeEnchant(enchantment);
                    }
                    return;
                }
                for (int i = 0; i < targets.length; i++) {
                    Enchantment enchantment = targets[i];
                    if (resultMeta.hasEnchant(enchantment)) {
                        resultMeta.removeEnchant(enchantment);
                    }
                }
            })
        );
    }

    /**
     * @return null 表示没有写 data, 即清空全部
     */
    private @Nullable Enchantment[] parseRemoveTargets(@Nullable ConfigurationSection data) {
        if (data == null || data.getKeys(false).isEmpty()) {
            return null;
        }
        List<String> names = data.getStringList("value");
        if (names.isEmpty()) {
            names = List.copyOf(data.getKeys(false));
        }
        List<Enchantment> targets = new ArrayList<>(names.size());
        for (String name : names) {
            NamespacedKey key = NamespacedKey.fromString(name);
            Enchantment enchantment = key != null ? Registry.ENCHANTMENT.get(key) : null;
            if (enchantment == null) {
                CrypticLib.warn(COMPONENT_NAME + "/remove has unknown enchantment '" + name + "', skipped");
                continue;
            }
            targets.add(enchantment);
        }
        return targets.isEmpty() ? EMPTY_ENCHANTMENTS : targets.toArray(EMPTY_ENCHANTMENTS);
    }

    private record EnchantmentEntry(Enchantment enchantment, ValueProvider<Integer> level) {
    }

    private EnchantmentEntry[] parseEnchantments(@Nullable ConfigurationSection data) {
        if (data == null) return EMPTY_ENTRIES;
        List<EnchantmentEntry> result = new ArrayList<>();
        for (String key : data.getKeys(false)) {
            NamespacedKey nk = NamespacedKey.fromString(key);
            Enchantment ench = nk != null ? Registry.ENCHANTMENT.get(nk) : null;
            if (ench != null) {
                ValueProvider<Integer> level = ValueProviders.integer(data, key, 0, COMPONENT_NAME + "/" + key);
                result.add(new EnchantmentEntry(ench, level));
            }
        }
        return result.isEmpty() ? EMPTY_ENTRIES : result.toArray(EMPTY_ENTRIES);
    }

}
