package pers.yufiria.craftorithm.resultprocessor.impl;

import crypticlib.CrypticLib;
import crypticlib.util.ReflectionHelper;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.resultprocessor.ComponentProcessorFactory;
import pers.yufiria.craftorithm.resultprocessor.ResultProcessor;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorContext;
import pers.yufiria.craftorithm.resultprocessor.behavior.BehaviorRegistrar;
import pers.yufiria.craftorithm.resultprocessor.behavior.Behaviors;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public enum CustomPersistentDataProcessorFactory implements ComponentProcessorFactory {

    INSTANCE;

    public static final String COMPONENT_NAME = "custom_persistent_data";

    private static final Map<String, PersistentDataType<?, ?>> KNOWN_DATA_TYPES = Map.ofEntries(
        Map.entry("BYTE", PersistentDataType.BYTE),
        Map.entry("SHORT", PersistentDataType.SHORT),
        Map.entry("INTEGER", PersistentDataType.INTEGER),
        Map.entry("LONG", PersistentDataType.LONG),
        Map.entry("FLOAT", PersistentDataType.FLOAT),
        Map.entry("DOUBLE", PersistentDataType.DOUBLE),
        Map.entry("BOOLEAN", PersistentDataType.BOOLEAN),
        Map.entry("STRING", PersistentDataType.STRING),
        Map.entry("BYTE_ARRAY", PersistentDataType.BYTE_ARRAY),
        Map.entry("INTEGER_ARRAY", PersistentDataType.INTEGER_ARRAY),
        Map.entry("LONG_ARRAY", PersistentDataType.LONG_ARRAY),
        Map.entry("TAG_CONTAINER", PersistentDataType.TAG_CONTAINER)
    );

    private record PdcEntry<T, Z>(NamespacedKey key, PersistentDataType<T, Z> type, Z value) {
        void apply(PersistentDataContainer pdc) {
            pdc.set(key, type, value);
        }
    }

    @Override
    public String componentName() {
        return COMPONENT_NAME;
    }

    @Override
    public void declareBehaviors(BehaviorRegistrar registrar) {
        registrar.behavior(Behaviors.COPY_FROM_SOURCE, this::createCopyFromSource)
            .behavior(Behaviors.ADD, this::createAdd)
            .behavior(Behaviors.SET, this::createSet)
            .behavior(Behaviors.MERGE_SOURCE, this::createMergeSource)
            .behavior(Behaviors.REMOVE, this::createRemove);
    }

    private ResultProcessor createCopyFromSource(BehaviorContext context, @Nullable ConfigurationSection data) {
        NamespacedKey key = parseKey(data);
        PersistentDataType<?, ?> type = parseType(data);
        return context.requireSource((sourceItem, resultItem, player) -> {
            ItemMeta sourceMeta = sourceItem.meta();
            if (sourceMeta == null) {
                return;
            }
            PersistentDataContainer sourcePdc = sourceMeta.getPersistentDataContainer();
            if (key != null && type != null) {
                if (!sourcePdc.has(key, type)) {
                    return;
                }
                resultItem.edit(resultMeta -> copyPdcValue(sourcePdc, resultMeta.getPersistentDataContainer(), key, type));
                return;
            }
            if (sourcePdc.isEmpty()) {
                return;
            }
            resultItem.edit(resultMeta -> sourcePdc.copyTo(resultMeta.getPersistentDataContainer(), true));
        });
    }

    private ResultProcessor createAdd(BehaviorContext context, @Nullable ConfigurationSection data) {
        if (data == null || data.getKeys(false).isEmpty()) {
            //配置缺 data 时只降级这一个组件并告警, 不影响同配方的其它组件
            CrypticLib.warn(COMPONENT_NAME + " add requires data with entries, this processor will be skipped");
            return context.processor((sourceItem, resultItem, player) -> {
            });
        }
        PdcEntry<?, ?>[] entries = parseEntries(data);
        return context.processor((sourceItem, resultItem, player) ->
            resultItem.edit(resultMeta -> writeEntries(resultMeta.getPersistentDataContainer(), entries))
        );
    }

    /**
     * 清空结果物品的全部持久数据后写入
     */
    private ResultProcessor createSet(BehaviorContext context, @Nullable ConfigurationSection data) {
        PdcEntry<?, ?>[] entries = data != null ? parseEntries(data) : new PdcEntry<?, ?>[0];
        return context.processor((sourceItem, resultItem, player) ->
            resultItem.edit(resultMeta -> {
                PersistentDataContainer resultPdc = resultMeta.getPersistentDataContainer();
                if (!resultPdc.isEmpty()) {
                    for (NamespacedKey key : List.copyOf(resultPdc.getKeys())) {
                        resultPdc.remove(key);
                    }
                }
                writeEntries(resultPdc, entries);
            })
        );
    }

    private static PdcEntry<?, ?>[] parseEntries(ConfigurationSection data) {
        List<PdcEntry<?, ?>> entries = new ArrayList<>();
        for (String keyStr : data.getKeys(false)) {
            NamespacedKey entryKey = NamespacedKey.fromString(keyStr);
            if (entryKey == null) continue;
            Object value = data.get(keyStr);
            if (value instanceof String s) {
                entries.add(new PdcEntry<>(entryKey, PersistentDataType.STRING, s));
            } else if (value instanceof Integer i) {
                entries.add(new PdcEntry<>(entryKey, PersistentDataType.INTEGER, i));
            } else if (value instanceof Long l) {
                entries.add(new PdcEntry<>(entryKey, PersistentDataType.LONG, l));
            } else if (value instanceof Double d) {
                entries.add(new PdcEntry<>(entryKey, PersistentDataType.DOUBLE, d));
            } else if (value instanceof Float f) {
                entries.add(new PdcEntry<>(entryKey, PersistentDataType.FLOAT, f));
            } else if (value instanceof Byte b) {
                entries.add(new PdcEntry<>(entryKey, PersistentDataType.BYTE, b));
            } else if (value instanceof Boolean b) {
                entries.add(new PdcEntry<>(entryKey, PersistentDataType.BOOLEAN, b));
            } else {
                entries.add(new PdcEntry<>(entryKey, PersistentDataType.STRING, String.valueOf(value)));
            }
        }
        return entries.toArray(new PdcEntry<?, ?>[0]);
    }

    private static void writeEntries(PersistentDataContainer pdc, PdcEntry<?, ?>[] entries) {
        for (int i = 0; i < entries.length; i++) {
            entries[i].apply(pdc);
        }
    }

    private ResultProcessor createMergeSource(BehaviorContext context, @Nullable ConfigurationSection data) {
        NamespacedKey key = parseKey(data);
        PersistentDataType<?, ?> type = parseType(data);
        return context.requireSource((sourceItem, resultItem, player) -> {
            ItemMeta sourceMeta = sourceItem.meta();
            if (sourceMeta == null) {
                return;
            }
            PersistentDataContainer sourcePdc = sourceMeta.getPersistentDataContainer();
            if (key != null && type != null) {
                if (!sourcePdc.has(key, type)) {
                    return;
                }
                resultItem.edit(resultMeta -> {
                    PersistentDataContainer resultPdc = resultMeta.getPersistentDataContainer();
                    if (!resultPdc.has(key, type)) {
                        copyPdcValue(sourcePdc, resultPdc, key, type);
                    }
                });
                return;
            }
            if (sourcePdc.isEmpty()) {
                return;
            }
            resultItem.edit(resultMeta -> sourcePdc.copyTo(resultMeta.getPersistentDataContainer(), false));
        });
    }

    private ResultProcessor createRemove(BehaviorContext context, @Nullable ConfigurationSection data) {
        NamespacedKey[] targets = parseRemoveTargets(data);
        return context.processor((sourceItem, resultItem, player) ->
            resultItem.edit(resultMeta -> {
                PersistentDataContainer resultPdc = resultMeta.getPersistentDataContainer();
                if (resultPdc.isEmpty()) {
                    return;
                }
                if (targets == null) {
                    for (NamespacedKey key : List.copyOf(resultPdc.getKeys())) {
                        resultPdc.remove(key);
                    }
                    return;
                }
                for (int i = 0; i < targets.length; i++) {
                    resultPdc.remove(targets[i]);
                }
            })
        );
    }

    /**
     * @return null 表示没有写 data, 即清空全部
     */
    private @Nullable NamespacedKey[] parseRemoveTargets(@Nullable ConfigurationSection data) {
        if (data == null || data.getKeys(false).isEmpty()) {
            return null;
        }
        // value 为统一写法, keys 与 key 为旧写法保留
        List<String> names = data.getStringList("value");
        if (names.isEmpty()) {
            names = data.getStringList("keys");
        }
        if (names.isEmpty()) {
            String singleKey = data.getString("key");
            if (singleKey != null) {
                names = List.of(singleKey);
            }
        }
        List<NamespacedKey> targets = new ArrayList<>(names.size());
        for (String name : names) {
            NamespacedKey key = NamespacedKey.fromString(name);
            if (key == null) {
                CrypticLib.warn(COMPONENT_NAME + "/remove has invalid key '" + name + "', skipped");
                continue;
            }
            targets.add(key);
        }
        return targets.toArray(new NamespacedKey[0]);
    }

    @Nullable
    private NamespacedKey parseKey(@Nullable ConfigurationSection data) {
        if (data == null) return null;
        String keyStr = data.getString("key");
        if (keyStr != null) {
            return NamespacedKey.fromString(keyStr);
        }
        return null;
    }

    @Nullable
    private PersistentDataType<?, ?> parseType(@Nullable ConfigurationSection data) {
        if (data == null) return null;
        String typeStr = data.getString("type");
        if (typeStr != null) {
            return parseDataType(typeStr);
        }
        return null;
    }

    private PersistentDataType<?, ?> parseDataType(String typeStr) {
        String upperTypeStr = typeStr.toUpperCase(Locale.ROOT);
        PersistentDataType<?, ?> known = KNOWN_DATA_TYPES.get(upperTypeStr);
        if (known != null) {
            return known;
        }
        try {
            Field field = ReflectionHelper.getField(PersistentDataType.class, upperTypeStr);
            if (field == null) {
                CrypticLib.warn("Unknown PersistentDataType: " + typeStr);
                return null;
            }
            Object dataType = ReflectionHelper.getFieldObj(field, null);
            if (dataType == null) {
                CrypticLib.warn("Unknown PersistentDataType: " + typeStr);
                return null;
            }
            return (PersistentDataType<?, ?>) dataType;
        } catch (NoSuchFieldException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    private <T, Z> void copyPdcValue(PersistentDataContainer from, PersistentDataContainer to, NamespacedKey key, PersistentDataType<T, Z> type) {
        Z value = from.get(key, type);
        if (value != null) {
            to.set(key, type, value);
        }
    }

}
