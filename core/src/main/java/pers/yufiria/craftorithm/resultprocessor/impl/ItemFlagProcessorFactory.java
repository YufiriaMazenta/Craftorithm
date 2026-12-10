package pers.yufiria.craftorithm.resultprocessor.impl;

import crypticlib.CrypticLib;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.resultprocessor.ComponentProcessorFactory;
import pers.yufiria.craftorithm.resultprocessor.ResultProcessor;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorContext;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorRegistrar;
import pers.yufiria.craftorithm.resultprocessor.behavior.Behaviors;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public enum ItemFlagProcessorFactory implements ComponentProcessorFactory {

    INSTANCE;

    public static final String COMPONENT_NAME = "item_flag";
    private static final ItemFlag[] ALL_FLAGS = ItemFlag.values();
    private static final ItemFlag[] EMPTY_FLAGS = new ItemFlag[0];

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
     * 复制为完全覆盖，先清空结果已有的 flag
     */
    private ResultProcessor copyFromSource(BehaviorContext context) {
        return context.requireSource((sourceItem, resultItem, player) -> {
            ItemMeta sourceMeta = sourceItem.meta();
            if (sourceMeta == null) {
                return;
            }
            Set<ItemFlag> sourceFlags = sourceMeta.getItemFlags();
            resultItem.edit(resultMeta -> {
                resultMeta.removeItemFlags(ALL_FLAGS);
                if (!sourceFlags.isEmpty()) {
                    resultMeta.addItemFlags(sourceFlags.toArray(EMPTY_FLAGS));
                }
            });
        });
    }

    /**
     * 合并保留结果已有的 flag，仅追加源的 flag
     */
    private ResultProcessor mergeSource(BehaviorContext context) {
        return context.requireSource((sourceItem, resultItem, player) -> {
            ItemMeta sourceMeta = sourceItem.meta();
            if (sourceMeta == null) {
                return;
            }
            Set<ItemFlag> sourceFlags = sourceMeta.getItemFlags();
            if (sourceFlags.isEmpty()) {
                return;
            }
            resultItem.edit(resultMeta -> resultMeta.addItemFlags(sourceFlags.toArray(EMPTY_FLAGS)));
        });
    }

    private ResultProcessor add(BehaviorContext context, @Nullable ConfigurationSection data) {
        ItemFlag[] flags = parseFlags(data != null ? data.getStringList("value") : List.of());
        return context.processor((sourceItem, resultItem, player) -> {
            if (flags.length == 0) {
                return;
            }
            resultItem.edit(resultMeta -> resultMeta.addItemFlags(flags));
        });
    }

    /**
     * 清空结果物品的标志后写入
     */
    private ResultProcessor set(BehaviorContext context, @Nullable ConfigurationSection data) {
        ItemFlag[] flags = parseFlags(data != null ? data.getStringList("value") : List.of());
        return context.processor((sourceItem, resultItem, player) ->
            resultItem.edit(resultMeta -> {
                resultMeta.removeItemFlags(ALL_FLAGS);
                if (flags.length > 0) {
                    resultMeta.addItemFlags(flags);
                }
            })
        );
    }

    private ResultProcessor remove(BehaviorContext context, @Nullable ConfigurationSection data) {
        ItemFlag[] targets = parseRemoveTargets(data);
        return context.processor((sourceItem, resultItem, player) ->
            resultItem.edit(resultMeta -> {
                if (targets == null) {
                    resultMeta.removeItemFlags(ALL_FLAGS);
                    return;
                }
                if (targets.length > 0) {
                    resultMeta.removeItemFlags(targets);
                }
            })
        );
    }

    /**
     * @return null 表示没有写 data, 即清空全部
     */
    private @Nullable ItemFlag[] parseRemoveTargets(@Nullable ConfigurationSection data) {
        if (data == null || data.getKeys(false).isEmpty()) {
            return null;
        }
        return parseFlags(data.getStringList("value"));
    }

    private ItemFlag[] parseFlags(List<String> names) {
        if (names.isEmpty()) {
            return EMPTY_FLAGS;
        }
        List<ItemFlag> flags = new ArrayList<>(names.size());
        for (String name : names) {
            ItemFlag flag = parseItemFlag(name);
            if (flag != null) {
                flags.add(flag);
            }
        }
        return flags.isEmpty() ? EMPTY_FLAGS : flags.toArray(EMPTY_FLAGS);
    }

    @Nullable
    private ItemFlag parseItemFlag(String flagName) {
        try {
            return ItemFlag.valueOf(flagName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            CrypticLib.warn("Unknown ItemFlag: " + flagName);
            return null;
        }
    }

}
