package pers.yufiria.craftorithm.item;

import com.google.common.base.Preconditions;
import crypticlib.CrypticLib;
import crypticlib.CrypticLibPlugin;
import crypticlib.config.BukkitConfigWrapper;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.util.ItemHelper;
import crypticlib.util.Lazy;
import crypticlib.util.MaterialHelper;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;
import pers.yufiria.craftorithm.Craftorithm;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.IngredientRestrictionRegistry;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.IngredientRestrictionRule;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@LifecycleTaskConfig(
    schedules = {
        @LifecycleSchedule(phase = LifecyclePhase.ACTIVE, priority = 1),
        @LifecycleSchedule(phase = LifecyclePhase.RELOAD, priority = 1, isAsync = true),
        @LifecycleSchedule(phase = LifecyclePhase.DISABLE, priority = 1)
    }
)
public enum ItemManager implements LifecycleTask {

    INSTANCE;


    private static final ItemProvider[] EMPTY_PROVIDERS = new ItemProvider[0];
    private static final IngredientRestrictionRule[] EMPTY_RULES = new IngredientRestrictionRule[0];

    private volatile Map<String, ItemProvider> itemProviderMap = Map.of();
    private volatile ItemProvider[] itemProviderArray = new ItemProvider[0];
    private BukkitConfigWrapper itemPacksConfig;
    private final Map<String, ItemPack> itemPacks = new ConcurrentHashMap<>();
    //重载在异步线程进行,而该列表会被主线程的合成事件读取,因此使用不可变快照整体替换
    private volatile List<IngredientRestrictionRule> ingredientRestrictionRules = List.of();
    private volatile IngredientRestrictionRule[] ingredientRestrictionRuleArray = new IngredientRestrictionRule[0];
    //以下视图缓存针对的底层集合均为final字段且只做clear/重填与单条增删, 引用从不替换, 视图恒有效, 无需失效
    private final Lazy<Set<String>> lazyItemPackIdsView = Lazy.of(() -> Collections.unmodifiableSet(itemPacks.keySet()));

    private void publishProviders(Map<String, ItemProvider> next) {
        if (next.isEmpty()) {
            itemProviderMap = Map.of();
            itemProviderArray = EMPTY_PROVIDERS;
        } else {
            itemProviderMap = Collections.unmodifiableMap(next);
            itemProviderArray = next.values().toArray(EMPTY_PROVIDERS);
        }
    }

    /**
     * 注册一个物品提供源
     *
     * @param itemProvider
     */
    public synchronized void regItemProvider(ItemProvider itemProvider) {
        Preconditions.checkArgument(
            !itemProvider.namespace().equalsIgnoreCase(NamespacedKey.MINECRAFT),
            "Item provider cannot use namespace minecraft"
        );
        Map<String, ItemProvider> next = new LinkedHashMap<>(itemProviderMap);
        next.put(itemProvider.namespace(), itemProvider);
        publishProviders(next);
    }

    /**
     * 删除一个物品提供源
     *
     * @param providerNamespace
     * @return
     */
    public synchronized ItemProvider removeItemProvider(String providerNamespace) {
        Map<String, ItemProvider> next = new LinkedHashMap<>(itemProviderMap);
        ItemProvider removed = next.remove(providerNamespace);
        if (removed != null) {
            removed.clearCache();
        }
        publishProviders(next);
        return removed;
    }

    /**
     * 重置物品提供源列表
     */
    @ApiStatus.Internal
    public synchronized void resetItemProviders() {
        for (ItemProvider provider : itemProviderArray) {
            provider.clearCache();
        }
        itemProviderMap = Map.of();
        itemProviderArray = EMPTY_PROVIDERS;
    }

    @ApiStatus.Internal
    public synchronized void replaceItemProviders(List<ItemProvider> providers) {
        for (ItemProvider oldProvider : itemProviderArray) {
            oldProvider.clearCache();
        }
        Map<String, ItemProvider> next = new LinkedHashMap<>(providers.size() * 2);
        for (ItemProvider provider : providers) {
            Preconditions.checkArgument(!provider.namespace().equalsIgnoreCase(NamespacedKey.MINECRAFT),
                "Item provider cannot use namespace minecraft");
            next.put(provider.namespace(), provider);
        }
        publishProviders(next);
    }

    /**
     * 已注册的物品提供源, 按挂钩优先级顺序
     */
    public Map<String, ItemProvider> itemProviders() {
        return itemProviderMap;
    }

    /**
     * 已注册的物品提供源快照数组（按挂钩优先级顺序），热路径零分配遍历用，调用方不得修改数组元素
     */
    public ItemProvider[] itemProviderArray() {
        return itemProviderArray;
    }

    /**
     * 按命名空间直接获取已注册的物品提供源，不存在返回 null
     */
    public @Nullable ItemProvider itemProvider(@NotNull String namespace) {
        return itemProviderMap.get(namespace);
    }

    /**
     * 根据名字获取一个物品
     *
     * @return 获取到的物品，不存在返回 Optional.empty()
     */
    public Optional<ItemStack> matchItem(NamespacedItemId itemId) {
        if (itemId == null) {
            return Optional.empty();
        }
        return matchItem(itemId, 1, null);
    }

    /**
     * 根据名字获取一个物品
     *
     * @return 获取到的物品，不存在返回 Optional.empty()
     */
    public Optional<ItemStack> matchItem(NamespacedItemIdStack stackedItemId) {
        return matchItem(stackedItemId, null);
    }

    /**
     * 根据名字获取一个物品,并解析玩家变量
     *
     * @return 获取到的物品，不存在返回 Optional.empty()
     */
    public Optional<ItemStack> matchItem(NamespacedItemIdStack stackedItemId, @Nullable OfflinePlayer player) {
        if (stackedItemId == null) {
            //fromString 是 @Nullable: 配置漏写或写错时直接返回空, 由上层给出可读的错误提示
            return Optional.empty();
        }
        return matchItem(stackedItemId.itemId(), stackedItemId.rawAmount(), player);
    }

    private Optional<ItemStack> matchItem(NamespacedItemId itemId, int amount, @Nullable OfflinePlayer player) {
        ItemProvider provider = itemProviderMap.get(itemId.namespace());
        if (provider == null) {
            return matchVanillaItem(itemId, amount);
        }
        ItemStack item = matchFromProvider(provider, itemId.itemId(), amount, player);
        return item != null ? Optional.of(item) : Optional.empty();
    }

    private @Nullable ItemStack matchFromProvider(
        ItemProvider provider,
        String rawItemId,
        int amount,
        @Nullable OfflinePlayer player
    ) {
        ItemStack item;
        try {
            item = player != null
                ? provider.matchItem(rawItemId, player)
                : provider.matchItem(rawItemId);
        } catch (Throwable t) {
            provider.logError(t);
            return null;
        }
        if (item == null) {
            return null;
        }
        if (item.getAmount() != amount) {
            //克隆后再改数量, 避免污染提供源可能返回的缓存物品实例
            item = item.clone();
            item.setAmount(amount);
        }
        return item;
    }

    /**
     * 刷新物品
     * 仅对存在动态数据的物品生效
     *
     * @param result 待刷新的物品, 会被就地修改
     * @param player 解析物品时用于替换玩家变量的玩家, 可为null
     */
    public void refreshItem(ItemStack result, @Nullable OfflinePlayer player) {
        if (ItemHelper.isAir(result) || !result.hasItemMeta()) {
            return;
        }
        NamespacedItemId itemId = matchItemIdFromProvidersRaw(result);
        if (itemId == null || itemId.isVanillaItem()) {
            return;
        }
        ItemProvider provider = itemProviderMap.get(itemId.namespace());
        if (provider == null) {
            return;
        }
        ItemStack refreshItem = matchFromProvider(provider, itemId.itemId(), 1, player);
        if (refreshItem != null && !result.isSimilar(refreshItem)) {
            result.setItemMeta(refreshItem.getItemMeta());
        }
    }

    /**
     * 热路径无包装获取物品 ID（不回退原版），空气或带数据但无提供源认领时返回 null
     */
    public @Nullable NamespacedItemId matchItemIdRaw(@Nullable ItemStack item) {
        if (ItemHelper.isAir(item)) {
            return null;
        }
        if (!item.hasItemMeta()) {
            return NamespacedItemId.fromMaterial(item.getType());
        }
        return matchItemIdFromProvidersRaw(item);
    }

    /**
     * 热路径无包装获取物品 ID（无提供源认领时回退为原版 ID），空气返回 null
     */
    public @Nullable NamespacedItemId matchItemIdOrVanillaRaw(@Nullable ItemStack item) {
        if (ItemHelper.isAir(item)) {
            return null;
        }
        if (!item.hasItemMeta()) {
            return NamespacedItemId.fromMaterial(item.getType());
        }
        NamespacedItemId itemId = matchItemIdFromProvidersRaw(item);
        return itemId != null ? itemId : NamespacedItemId.fromMaterial(item.getType());
    }

    /**
     * 获取一个物品的完整id,包含命名空间和id
     * 如果该物品完全没有数据值, 那么将会返回原版物品id
     *
     * @param item 传入的物品
     * @return 传入的物品id，未找到返回 Optional.empty()
     */
    public Optional<NamespacedItemIdStack> matchItemId(ItemStack item, boolean ignoreAmount) {
        NamespacedItemId itemId = matchItemIdRaw(item);
        if (itemId == null) {
            return Optional.empty();
        }
        return Optional.of(stackOf(itemId, item, ignoreAmount));
    }

    /**
     * 获取一个物品的完整id,包含命名空间和id
     * 如果无法在已经挂钩的其他插件里找到这个物品，但它又不为空气，那么将会返回原版物品id
     * 与{@link ItemManager#matchItemId(ItemStack, boolean)}不同, 无论物品是否有数据值, 在没有其他插件认领的情况下都会返回原版物品id
     *
     * @param item 传入的物品
     * @return 传入的物品id
     */
    public Optional<NamespacedItemIdStack> matchItemIdOrVanilla(ItemStack item, boolean ignoreAmount) {
        NamespacedItemId itemId = matchItemIdOrVanillaRaw(item);
        if (itemId == null) {
            return Optional.empty();
        }
        return Optional.of(stackOf(itemId, item, ignoreAmount));
    }

    /**
     * 遍历所有物品提供源尝试匹配物品id
     */
    private @Nullable NamespacedItemId matchItemIdFromProvidersRaw(ItemStack item) {
        ItemProvider[] providers = itemProviderArray;
        for (int i = 0; i < providers.length; i++) {
            ItemProvider provider = providers[i];
            NamespacedItemId namespacedItemId;
            try {
                namespacedItemId = provider.matchItemId(item);
            } catch (Throwable t) {
                provider.logError(t);
                continue;
            }
            if (namespacedItemId != null) {
                return namespacedItemId;
            }
        }
        return null;
    }

    /**
     * 将物品id与物品数量组合为物品id栈
     *
     * @param itemId       物品id
     * @param item         取数量的物品
     * @param ignoreAmount 是否忽略数量, 为true时数量恒为1
     */
    private NamespacedItemIdStack stackOf(NamespacedItemId itemId, ItemStack item, boolean ignoreAmount) {
        return new NamespacedItemIdStack(itemId, ignoreAmount ? 1 : item.getAmount());
    }

    /**
     * 获取一个物品的完整ID,包含命名空间与id,如果物品未找到,会将此物品保存
     *
     * @param item 传入的物品
     * @return 传入的物品id
     */
    public @Nullable NamespacedItemIdStack matchItemIdOrCreate(ItemStack item, boolean ignoreAmount) {
        if (ItemHelper.isAir(item)) {
            return null;
        }
        if (item.hasItemMeta()) {
            NamespacedItemId itemId = matchItemIdFromProvidersRaw(item);
            if (itemId != null) {
                return stackOf(itemId, item, ignoreAmount);
            }
            //未能被任何物品源识别时, 保存到内置物品源
            return CraftorithmItemProvider.INSTANCE.saveItem(item, ignoreAmount);
        }
        return stackOf(NamespacedItemId.fromMaterial(item.getType()), item, ignoreAmount);
    }

    /**
     * 获取原版物品
     *
     * @param itemId 物品的ID
     * @param amount 物品数量
     * @return 物品，不存在返回 Optional.empty()
     */
    public Optional<ItemStack> matchVanillaItem(NamespacedItemId itemId, int amount) {
        Material material = itemId.vanillaMaterial();
        if (material == null) {
            material = MaterialHelper.matchMaterial(itemId.toString());
            if (material == null) {
                return Optional.empty();
            }
        }
        return Optional.of(new ItemStack(material, amount));
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifecycle) {
        switch (lifecycle) {
            case ACTIVE -> {
                itemPacksConfig = new BukkitConfigWrapper(Craftorithm.instance(), "item_packs.yml");
            }
            case RELOAD -> {
                reloadItemPacks();
                reloadIngredientRestrictionRules();
            }
            case DISABLE -> {
                resetItemProviders();
                itemPacks.clear();
                ingredientRestrictionRules = List.of();
                ingredientRestrictionRuleArray = EMPTY_RULES;
            }
        }
    }

    private void reloadItemPacks() {
        itemPacksConfig.reloadConfig();
        YamlConfiguration config = itemPacksConfig.config();
        //先收集全部定义, 再递归解析本轮依赖, 不依赖YAML顺序或上一轮的全局表
        Map<String, List<String>> definitions = new LinkedHashMap<>();
        for (String key : config.getKeys(false)) {
            List<String> itemIdStrList = config.getStringList(key);
            if (!itemIdStrList.isEmpty()) {
                definitions.put(key, itemIdStrList);
            }
        }
        Map<String, ItemPack> loaded = ItemPackLoader.loadAll(
            definitions,
            (packId, throwable) -> CrypticLib.error("Failed to load item pack " + packId, throwable)
        );
        itemPacks.clear();
        itemPacks.putAll(loaded);
    }

    public @Nullable ItemPack getItemPack(String itemPackId) {
        return itemPacks.get(itemPackId);
    }

    public @Unmodifiable Set<String> itemPackIds() {
        return lazyItemPackIdsView.get();
    }

    //合成限制规则相关

    private void reloadIngredientRestrictionRules() {
        List<IngredientRestrictionRule> rules = new ArrayList<>();
        for (ConfigurationSection section : PluginConfigs.INGREDIENT_RESTRICTION_RULES.value()) {
            IngredientRestrictionRule rule = IngredientRestrictionRegistry.INSTANCE.create(section);
            if (rule == null) {
                CrypticLib.error("Unknown ingredient restriction rule type: " + section.getString("type", ""));
                continue;
            }
            rules.add(rule);
        }
        //全部构建完成后再整体替换,避免合成事件读到已清空或只填了一部分的规则列表
        ingredientRestrictionRules = List.copyOf(rules);
        ingredientRestrictionRuleArray = rules.isEmpty() ? EMPTY_RULES : rules.toArray(EMPTY_RULES);
    }

    private static boolean isItemAllowed(
        @Nullable ItemStack item,
        IngredientRestrictionRule[] rules,
        NamespacedKey recipeKey
    ) {
        if (ItemHelper.isAir(item)) {
            return true;
        }
        for (int i = 0; i < rules.length; i++) {
            if (rules[i].isBlocked(item, recipeKey)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 检查单个物品是否允许参与指定配方（零数组分配重载）
     */
    public boolean canCraft(@Nullable ItemStack item, NamespacedKey recipeKey) {
        IngredientRestrictionRule[] rules = ingredientRestrictionRuleArray;
        return rules.length == 0 || isItemAllowed(item, rules, recipeKey);
    }

    /**
     * 检查两个物品是否允许参与指定配方（零数组分配重载）
     */
    public boolean canCraft(@Nullable ItemStack item1, @Nullable ItemStack item2, NamespacedKey recipeKey) {
        IngredientRestrictionRule[] rules = ingredientRestrictionRuleArray;
        if (rules.length == 0) {
            return true;
        }
        return isItemAllowed(item1, rules, recipeKey)
            && isItemAllowed(item2, rules, recipeKey);
    }

    /**
     * 检查三个物品是否允许参与指定配方（零数组分配重载）
     */
    public boolean canCraft(
        @Nullable ItemStack item1,
        @Nullable ItemStack item2,
        @Nullable ItemStack item3,
        NamespacedKey recipeKey
    ) {
        IngredientRestrictionRule[] rules = ingredientRestrictionRuleArray;
        if (rules.length == 0) {
            return true;
        }
        return isItemAllowed(item1, rules, recipeKey)
            && isItemAllowed(item2, rules, recipeKey)
            && isItemAllowed(item3, rules, recipeKey);
    }

    /**
     * 检查物品是否允许参与指定配方
     *
     * @param items     物品数组
     * @param recipeKey 配方的NamespacedKey
     * @return 允许合成返回true，被规则阻止返回false
     */
    public boolean canCraft(ItemStack[] items, NamespacedKey recipeKey) {
        //取一次快照,保证同一次判定内使用的是同一份规则
        IngredientRestrictionRule[] rules = ingredientRestrictionRuleArray;
        if (rules.length == 0)
            return true;
        for (int i = 0; i < items.length; i++) {
            if (!isItemAllowed(items[i], rules, recipeKey)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 检查物品是否允许参与指定配方
     *
     * @param items     物品列表
     * @param recipeKey 配方的NamespacedKey
     * @return 允许合成返回true，被规则阻止返回false
     */
    public boolean canCraft(List<ItemStack> items, NamespacedKey recipeKey) {
        //取一次快照,保证同一次判定内使用的是同一份规则
        IngredientRestrictionRule[] rules = ingredientRestrictionRuleArray;
        if (rules.length == 0)
            return true;
        for (int i = 0, size = items.size(); i < size; i++) {
            if (!isItemAllowed(items.get(i), rules, recipeKey)) {
                return false;
            }
        }
        return true;
    }

}