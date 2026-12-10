package pers.yufiria.craftorithm.resultprocessor.impl;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.resultprocessor.ComponentProcessorFactory;
import pers.yufiria.craftorithm.resultprocessor.ItemWrapper;
import pers.yufiria.craftorithm.resultprocessor.ResultProcessor;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorContext;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorRegistrar;
import pers.yufiria.craftorithm.resultprocessor.behavior.Behaviors;
import pers.yufiria.craftorithm.resultprocessor.value.ValueProvider;
import pers.yufiria.craftorithm.resultprocessor.value.ValueProviders;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public enum LoreProcessorFactory implements ComponentProcessorFactory {

    INSTANCE;

    public static final String COMPONENT_NAME = "lore";
    @SuppressWarnings("unchecked")
    private static final ValueProvider<String>[] EMPTY_LINES = new ValueProvider[0];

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

    private ResultProcessor copyFromSource(BehaviorContext context) {
        return context.requireSource((sourceItem, resultItem, player) -> {
            ItemMeta sourceMeta = sourceItem.meta();
            if (sourceMeta == null || !sourceMeta.hasLore()) {
                return;
            }
            List<String> sourceLore = sourceMeta.getLore();
            resultItem.edit(meta -> meta.setLore(sourceLore));
        });
    }

    /**
     * 合并为结果 lore 在前，源 lore 追加在后
     */
    private ResultProcessor mergeSource(BehaviorContext context) {
        return context.requireSource((sourceItem, resultItem, player) -> {
            ItemMeta sourceMeta = sourceItem.meta();
            if (sourceMeta == null || !sourceMeta.hasLore()) {
                return;
            }
            List<String> sourceLore = sourceMeta.getLore();
            resultItem.edit(meta -> {
                if (!meta.hasLore()) {
                    meta.setLore(sourceLore);
                    return;
                }
                List<String> currentLore = meta.getLore();
                List<String> merged = new ArrayList<>(currentLore.size() + sourceLore.size());
                merged.addAll(currentLore);
                merged.addAll(sourceLore);
                meta.setLore(merged);
            });
        });
    }

    /**
     * 追加到结果物品已有的 lore 之后
     */
    private ResultProcessor add(BehaviorContext context, @Nullable ConfigurationSection data) {
        ValueProvider<String>[] lines = parseValueProviders(data);
        return context.processor((sourceItem, resultItem, player) -> {
            if (lines.length == 0) {
                return;
            }
            List<String> parsed = parseLines(lines, sourceItem, resultItem, player);
            resultItem.edit(meta -> {
                if (!meta.hasLore()) {
                    meta.setLore(parsed);
                    return;
                }
                List<String> current = meta.getLore();
                List<String> merged = new ArrayList<>(current.size() + parsed.size());
                merged.addAll(current);
                merged.addAll(parsed);
                meta.setLore(merged);
            });
        });
    }

    /**
     * 整体替换结果物品的 lore
     */
    private ResultProcessor set(BehaviorContext context, @Nullable ConfigurationSection data) {
        ValueProvider<String>[] lines = parseValueProviders(data);
        return context.processor((sourceItem, resultItem, player) -> {
            List<String> parsed = parseLines(lines, sourceItem, resultItem, player);
            if (parsed.isEmpty() && lines.length > 0) {
                //所有行都求值失败时不要把原有 lore 清空
                return;
            }
            resultItem.edit(meta -> meta.setLore(parsed.isEmpty() ? null : parsed));
        });
    }

    @SuppressWarnings("unchecked")
    private ValueProvider<String>[] parseValueProviders(@Nullable ConfigurationSection data) {
        if (data == null) {
            return EMPTY_LINES;
        }
        List<String> rawLines = data.getStringList("value");
        if (rawLines.isEmpty()) {
            return EMPTY_LINES;
        }
        ValueProvider<String>[] providers = new ValueProvider[rawLines.size()];
        for (int i = 0; i < rawLines.size(); i++) {
            String line = rawLines.get(i);
            providers[i] = ValueProviders.textValue(line, line, COMPONENT_NAME + "/value");
        }
        return providers;
    }

    private List<String> parseLines(
        ValueProvider<String>[] lines,
        @Nullable ItemWrapper sourceItem,
        ItemWrapper resultItem,
        @Nullable Player player
    ) {
        List<String> parsed = new ArrayList<>(lines.length);
        for (int i = 0; i < lines.length; i++) {
            String text = lines[i].resolve(player, sourceItem, resultItem);
            if (text == null) {
                //脚本求值失败: 只跳过这一行
                continue;
            }
            parsed.add(ProcessorUtils.parseText(text, player));
        }
        return parsed;
    }

    private ResultProcessor remove(BehaviorContext context, @Nullable ConfigurationSection data) {
        Set<String> targets = parseRemoveTargets(data);
        return context.processor((sourceItem, resultItem, player) -> {
            if (targets == null) {
                resultItem.edit(meta -> meta.setLore(null));
                return;
            }
            if (targets.isEmpty()) {
                return;
            }
            resultItem.edit(meta -> {
                if (!meta.hasLore()) {
                    return;
                }
                List<String> current = new ArrayList<>(meta.getLore());
                current.removeAll(targets);
                meta.setLore(current.isEmpty() ? null : current);
            });
        });
    }

    /**
     * @return null 表示没有写 data, 即清空全部
     */
    private @Nullable Set<String> parseRemoveTargets(@Nullable ConfigurationSection data) {
        if (data == null || data.getKeys(false).isEmpty()) {
            return null;
        }
        return Set.copyOf(data.getStringList("value"));
    }

}
