package pers.yufiria.craftorithm.item;

import crypticlib.util.MaterialHelper;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class NamespacedItemId {

    private static final String MINECRAFT_PREFIX = NamespacedKey.MINECRAFT + ":";

    private final @NotNull String namespace;
    private final @NotNull String itemId;
    private final @NotNull String toString;
    private final boolean vanillaItem;
    private final @Nullable Material vanillaMaterial;
    private final int hashCode;

    /**
     * 原版材料到物品id的映射, 以 Material 的序号作为索引
     */
    private static final NamespacedItemId[] VANILLA_CACHE = new NamespacedItemId[Material.values().length];
    private static final Map<String, Material> VANILLA_KEY_TO_MATERIAL = buildVanillaMaterialMap();

    private static Map<String, Material> buildVanillaMaterialMap() {
        Material[] values = Material.values();
        Map<String, Material> map = new HashMap<>(values.length * 2);
        for (Material material : values) {
            if (material.isLegacy()) {
                continue;
            }
            map.put(material.getKey().getKey(), material);
        }
        return map;
    }

    @ApiStatus.Internal
    public NamespacedItemId(@NotNull String namespace, @NotNull String itemId) {
        this(namespace, itemId, resolveVanillaMaterial(namespace, itemId));
    }

    private NamespacedItemId(@NotNull String namespace, @NotNull String itemId, @Nullable Material vanillaMaterial) {
        this.namespace = namespace;
        this.itemId = itemId;
        this.toString = namespace + ":" + itemId;
        this.hashCode = Objects.hashCode(this.toString);
        this.vanillaItem = namespace.equals(NamespacedKey.MINECRAFT);
        this.vanillaMaterial = vanillaMaterial;
    }

    private static @Nullable Material resolveVanillaMaterial(@NotNull String namespace, @NotNull String itemId) {
        if (!NamespacedKey.MINECRAFT.equals(namespace)) {
            return null;
        }
        Material material = VANILLA_KEY_TO_MATERIAL.get(itemId);
        if (material != null) {
            return material;
        }
        return VANILLA_KEY_TO_MATERIAL.get(itemId.toLowerCase(Locale.ROOT));
    }

    public String namespace() {
        return namespace;
    }

    public String itemId() {
        return itemId;
    }

    public boolean isVanillaItem() {
        return vanillaItem;
    }

    public @Nullable Material vanillaMaterial() {
        return vanillaMaterial;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof NamespacedItemId that)) return false;

        return this.hashCode == that.hashCode && toString.equals(that.toString);
    }

    @Override
    public int hashCode() {
        return hashCode;
    }

    @Override
    public String toString() {
        return toString;
    }

    public static @NotNull NamespacedItemId of(@NotNull String namespace, @NotNull String itemId) {
        if (NamespacedKey.MINECRAFT.equals(namespace)) {
            Material material = VANILLA_KEY_TO_MATERIAL.get(itemId);
            if (material != null) {
                return fromMaterial(material);
            }
            Material lowerMaterial = VANILLA_KEY_TO_MATERIAL.get(itemId.toLowerCase(Locale.ROOT));
            return new NamespacedItemId(namespace, itemId, lowerMaterial);
        }
        return new NamespacedItemId(namespace, itemId, null);
    }

    public static @Nullable NamespacedItemId fromString(String string) {
        if (string == null || string.isEmpty()) return null;
        int splitIndex = string.indexOf(':');
        if (splitIndex == -1) {
            Material material = VANILLA_KEY_TO_MATERIAL.get(string);
            if (material == null) {
                material = VANILLA_KEY_TO_MATERIAL.get(string.toLowerCase(Locale.ROOT));
            }
            if (material == null) {
                material = MaterialHelper.matchMaterial(string);
            }
            return material != null ? fromMaterial(material) : null;
        }
        if (splitIndex == 9 && string.startsWith(MINECRAFT_PREFIX)) {
            String key = string.substring(10);
            Material material = VANILLA_KEY_TO_MATERIAL.get(key);
            if (material != null) {
                return fromMaterial(material);
            }
            Material lowerMaterial = VANILLA_KEY_TO_MATERIAL.get(key.toLowerCase(Locale.ROOT));
            return new NamespacedItemId(NamespacedKey.MINECRAFT, key, lowerMaterial);
        }
        return new NamespacedItemId(string.substring(0, splitIndex), string.substring(splitIndex + 1), null);
    }

    public static @NotNull NamespacedItemId fromMaterial(@NotNull Material material) {
        int ordinal = material.ordinal();
        NamespacedItemId cached = VANILLA_CACHE[ordinal];
        if (cached != null) {
            return cached;
        }
        NamespacedKey key = material.getKey();
        NamespacedItemId created = new NamespacedItemId(key.getNamespace(), key.getKey(), material);
        VANILLA_CACHE[ordinal] = created;
        return created;
    }

}