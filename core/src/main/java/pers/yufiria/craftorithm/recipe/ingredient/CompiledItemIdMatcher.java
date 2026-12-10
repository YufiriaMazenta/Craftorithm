package pers.yufiria.craftorithm.recipe.ingredient;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.ItemProvider;
import pers.yufiria.craftorithm.item.NamespacedItemId;

import java.util.*;

/**
 * 预编译的物品 ID 匹配器，在配方加载期拆分原版材质与自定义物品集合，
 * 在匹配热路径上实现 O(1) 材质快速拒绝与按命名空间定向查询。
 */
public final class CompiledItemIdMatcher implements ItemIdIngredientMatcher {

    public static final CompiledItemIdMatcher EMPTY = new CompiledItemIdMatcher(
        List.of(), null, null, null, null, null, null
    );

    private final Collection<NamespacedItemId> itemIds;
    private final @Nullable Material singleVanillaMaterial;
    private final @Nullable EnumSet<Material> vanillaMaterials;
    private final boolean hasVanilla;
    private final @Nullable NamespacedItemId singleCustomId;
    private final @Nullable Set<NamespacedItemId> customIds;
    private final @Nullable String singleCustomNamespace;
    private final @Nullable Set<String> customNamespaces;
    private final boolean hasCustom;

    private CompiledItemIdMatcher(
        Collection<NamespacedItemId> itemIds,
        @Nullable Material singleVanillaMaterial,
        @Nullable EnumSet<Material> vanillaMaterials,
        @Nullable NamespacedItemId singleCustomId,
        @Nullable Set<NamespacedItemId> customIds,
        @Nullable String singleCustomNamespace,
        @Nullable Set<String> customNamespaces
    ) {
        this.itemIds = itemIds;
        this.singleVanillaMaterial = singleVanillaMaterial;
        this.vanillaMaterials = vanillaMaterials;
        this.hasVanilla = singleVanillaMaterial != null || vanillaMaterials != null;
        this.singleCustomId = singleCustomId;
        this.customIds = customIds;
        this.singleCustomNamespace = singleCustomNamespace;
        this.customNamespaces = customNamespaces;
        this.hasCustom = singleCustomId != null || customIds != null;
    }

    public static CompiledItemIdMatcher ofMaterials(@NotNull Collection<Material> materials) {
        if (materials.isEmpty()) {
            return EMPTY;
        }
        EnumSet<Material> matSet = EnumSet.noneOf(Material.class);
        List<NamespacedItemId> ids = new ArrayList<>(materials.size());
        for (Material mat : materials) {
            if (mat != null && matSet.add(mat)) {
                ids.add(NamespacedItemId.fromMaterial(mat));
            }
        }
        if (matSet.isEmpty()) {
            return EMPTY;
        }
        Collection<NamespacedItemId> immutableIds = compactCollection(ids);
        if (matSet.size() == 1) {
            return new CompiledItemIdMatcher(immutableIds, matSet.iterator().next(), null, null, null, null, null);
        }
        return new CompiledItemIdMatcher(immutableIds, null, matSet, null, null, null, null);
    }

    public static CompiledItemIdMatcher ofSingle(@NotNull NamespacedItemId itemId) {
        List<NamespacedItemId> singleList = List.of(itemId);
        if (itemId.isVanillaItem()) {
            Material material = itemId.vanillaMaterial();
            if (material != null) {
                return new CompiledItemIdMatcher(singleList, material, null, null, null, null, null);
            }
        }
        return new CompiledItemIdMatcher(singleList, null, null, itemId, null, itemId.namespace(), null);
    }

    public static CompiledItemIdMatcher ofItemIds(@NotNull Collection<NamespacedItemId> sourceIds) {
        if (sourceIds.isEmpty()) {
            return EMPTY;
        }
        if (sourceIds.size() == 1) {
            return ofSingle(sourceIds.iterator().next());
        }

        EnumSet<Material> matSet = null;
        Set<NamespacedItemId> customSet = null;
        Set<String> namespaceSet = null;

        for (NamespacedItemId id : sourceIds) {
            if (id == null) {
                continue;
            }
            if (id.isVanillaItem()) {
                Material material = id.vanillaMaterial();
                if (material != null) {
                    if (matSet == null) {
                        matSet = EnumSet.noneOf(Material.class);
                    }
                    matSet.add(material);
                    continue;
                }
            }
            if (customSet == null) {
                customSet = new HashSet<>();
                namespaceSet = new HashSet<>();
            }
            customSet.add(id);
            namespaceSet.add(id.namespace());
        }

        if (matSet == null && customSet == null) {
            return EMPTY;
        }

        Collection<NamespacedItemId> immutableIds = compactCollection(sourceIds);

        Material singleMat = null;
        EnumSet<Material> multiMats = null;
        if (matSet != null) {
            if (matSet.size() == 1) {
                singleMat = matSet.iterator().next();
            } else {
                multiMats = matSet;
            }
        }

        NamespacedItemId singleCustom = null;
        Set<NamespacedItemId> multiCustom = null;
        String singleNs = null;
        Set<String> multiNs = null;
        if (customSet != null) {
            if (customSet.size() == 1) {
                singleCustom = customSet.iterator().next();
            } else {
                multiCustom = Set.copyOf(customSet);
            }
            if (namespaceSet.size() == 1) {
                singleNs = namespaceSet.iterator().next();
            } else {
                multiNs = Set.copyOf(namespaceSet);
            }
        }

        return new CompiledItemIdMatcher(immutableIds, singleMat, multiMats, singleCustom, multiCustom, singleNs, multiNs);
    }

    private static Collection<NamespacedItemId> compactCollection(Collection<NamespacedItemId> ids) {
        if (ids.size() >= PluginConfigs.INGREDIENT_USE_SET_THRESHOLD.value()) {
            return Set.copyOf(ids);
        }
        return List.copyOf(ids);
    }

    public boolean isEmpty() {
        return !hasVanilla && !hasCustom;
    }

    public boolean hasVanilla() {
        return hasVanilla;
    }

    public boolean hasCustom() {
        return hasCustom;
    }

    public @Nullable Material singleVanillaMaterial() {
        return singleVanillaMaterial;
    }

    public @Nullable Collection<Material> vanillaMaterials() {
        if (singleVanillaMaterial != null) {
            return List.of(singleVanillaMaterial);
        }
        return vanillaMaterials;
    }

    @Override
    public Collection<NamespacedItemId> itemIds() {
        return itemIds;
    }

    private boolean matchesVanillaMaterial(Material type) {
        return singleVanillaMaterial != null
            ? singleVanillaMaterial == type
            : (vanillaMaterials != null && vanillaMaterials.contains(type));
    }

    private boolean matchesCustomId(NamespacedItemId id) {
        return singleCustomId != null
            ? singleCustomId.equals(id)
            : (customIds != null && customIds.contains(id));
    }

    static boolean isAirMaterial(@Nullable Material type) {
        return type == null || type == Material.AIR || type == Material.CAVE_AIR || type == Material.VOID_AIR;
    }

    @Override
    public boolean matches(@NotNull ItemStack item) {
        if (!hasVanilla && !hasCustom) {
            return false;
        }
        if (item.getAmount() <= 0) {
            return false;
        }
        Material type = item.getType();
        if (isAirMaterial(type)) {
            return false;
        }
        if (!item.hasItemMeta()) {
            return hasVanilla && matchesVanillaMaterial(type);
        }

        if (PluginConfigs.INGREDIENT_TRY_ALL_POSSIBLE_ITEM_ID.value()) {
            return matchesTryAllWithMeta(item, type);
        }
        return matchesFirstClaimWithMeta(item, type);
    }

    private boolean matchesTryAllWithMeta(@NotNull ItemStack item, @NotNull Material type) {
        if (!hasCustom) {
            // 纯原版材料：先做 O(1) 材质拒绝，命中材质后再确认未被任何物品源认领
            if (!matchesVanillaMaterial(type)) {
                return false;
            }
            ItemProvider[] providers = ItemManager.INSTANCE.itemProviderArray();
            for (int i = 0; i < providers.length; i++) {
                ItemProvider provider = providers[i];
                try {
                    if (provider.matchItemId(item) != null) {
                        return false;
                    }
                } catch (Throwable t) {
                    provider.logError(t);
                }
            }
            return true;
        }

        if (!hasVanilla) {
            // 纯自定义材料：只查询目标命名空间对应的物品源，跳过所有无关插件
            if (singleCustomNamespace != null) {
                ItemProvider provider = ItemManager.INSTANCE.itemProvider(singleCustomNamespace);
                if (provider == null) {
                    return false;
                }
                try {
                    NamespacedItemId id = provider.matchItemId(item);
                    return id != null && matchesCustomId(id);
                } catch (Throwable t) {
                    provider.logError(t);
                    return false;
                }
            }
            if (customNamespaces != null) {
                for (String ns : customNamespaces) {
                    ItemProvider provider = ItemManager.INSTANCE.itemProvider(ns);
                    if (provider == null) {
                        continue;
                    }
                    try {
                        NamespacedItemId id = provider.matchItemId(item);
                        if (id != null && matchesCustomId(id)) {
                            return true;
                        }
                    } catch (Throwable t) {
                        provider.logError(t);
                    }
                }
            }
            return false;
        }

        // 混合（原版 + 自定义）：逐个物品源尝试，若被认领则不再回退原版
        boolean claimed = false;
        ItemProvider[] providers = ItemManager.INSTANCE.itemProviderArray();
        for (int i = 0; i < providers.length; i++) {
            ItemProvider provider = providers[i];
            NamespacedItemId itemId;
            try {
                itemId = provider.matchItemId(item);
            } catch (Throwable t) {
                provider.logError(t);
                continue;
            }
            if (itemId == null) {
                continue;
            }
            claimed = true;
            if (matchesCustomId(itemId)) {
                return true;
            }
        }
        return !claimed && matchesVanillaMaterial(type);
    }

    private boolean matchesFirstClaimWithMeta(@NotNull ItemStack item, @NotNull Material type) {
        if (!hasCustom) {
            // 纯原版材料：先做 O(1) 材质拒绝，命中材质后再确认未被任何物品源认领
            if (!matchesVanillaMaterial(type)) {
                return false;
            }
            return ItemManager.INSTANCE.matchItemIdRaw(item) == null;
        }
        NamespacedItemId itemId = ItemManager.INSTANCE.matchItemIdOrVanillaRaw(item);
        if (itemId == null) {
            return false;
        }
        if (itemId.isVanillaItem()) {
            return hasVanilla && matchesVanillaMaterial(type);
        }
        return matchesCustomId(itemId);
    }

}
