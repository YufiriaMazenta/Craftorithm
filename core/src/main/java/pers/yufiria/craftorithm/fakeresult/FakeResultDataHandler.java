package pers.yufiria.craftorithm.fakeresult;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibPlugin;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.listener.EventListener;
import crypticlib.util.ItemHelper;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.api.event.RecipeRegisterEvent;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.item.exception.ItemNotFoundException;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.util.EventUtils;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@EventListener
@LifecycleTaskConfig(
    schedules = {
        @LifecycleSchedule(phase = LifecyclePhase.RELOAD),
        @LifecycleSchedule(phase = LifecyclePhase.DISABLE)
    }
)
public enum FakeResultDataHandler implements Listener, LifecycleTask {

    INSTANCE;

    private static final String FAKE_RESULT_PREVIEW_CONFIG_KEY = "fake_result_preview";

    private final Map<NamespacedKey, ItemStack> recipeFakeResultMap = new ConcurrentHashMap<>();
    private final Map<UUID, CacheRecipeData> playerPreparingRecipe = new ConcurrentHashMap<>();
    private volatile boolean supportFakeResult = false;

    @EventHandler
    public void loadFakeResultConfig(RecipeRegisterEvent event) {
        if (event.isCancelled() || !supportFakeResult) {
            return;
        }
        YamlConfiguration recipeConfig = event.recipeConfig();
        if (!recipeConfig.isString(FAKE_RESULT_PREVIEW_CONFIG_KEY)) {
            return;
        }
        String fakeResultIdStr = recipeConfig.getString(FAKE_RESULT_PREVIEW_CONFIG_KEY);
        NamespacedItemIdStack fakeResultId = NamespacedItemIdStack.fromString(fakeResultIdStr);
        if (fakeResultId == null) {
            CrypticLib.warn("Failed to resolve fake result item from: " + fakeResultIdStr);
            return;
        }
        Optional<ItemStack> itemStack = ItemManager.INSTANCE.matchItem(fakeResultId);
        if (itemStack.isEmpty()) {
            throw new ItemNotFoundException("Can not find item: " + fakeResultId);
        }
        recipeFakeResultMap.put(event.recipeKey(), itemStack.get());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void refreshCraftingRecipeCache(PrepareItemCraftEvent event) {
        refreshPreviewCache(event, event.getRecipe(), event.getInventory().getResult(), 0);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void refreshSmithingRecipeCache(PrepareSmithingEvent event) {
        refreshPreviewCache(event, event.getInventory().getRecipe(), event.getInventory().getResult(), 3);
    }

    private void refreshPreviewCache(InventoryEvent event, @Nullable Recipe recipe, @Nullable ItemStack result, int resultSlot) {
        if (!supportFakeResult) {
            return;
        }
        if (recipeFakeResultMap.isEmpty() && playerPreparingRecipe.isEmpty()) {
            return;
        }
        Player viewer = EventUtils.getViewer(event).orElse(null);
        if (viewer == null) {
            return;
        }
        UUID playerId = viewer.getUniqueId();
        if (ItemHelper.isAir(result) || recipe == null) {
            if (!playerPreparingRecipe.isEmpty()) {
                playerPreparingRecipe.remove(playerId);
            }
            return;
        }
        NamespacedKey recipeKey = RecipeManager.INSTANCE.getRecipeKey(recipe);
        if (recipeKey == null || !recipeFakeResultMap.containsKey(recipeKey)) {
            // 只有真正配置了伪结果的配方才需要写入缓存，避免普通配方在发包线程触发额外查表
            if (!playerPreparingRecipe.isEmpty()) {
                playerPreparingRecipe.remove(playerId);
            }
            return;
        }
        playerPreparingRecipe.put(playerId, new CacheRecipeData(recipeKey, resultSlot));
    }

    public void updateAnvilPreview(UUID playerId, @Nullable NamespacedKey recipeKey) {
        if (recipeKey != null && recipeFakeResultMap.containsKey(recipeKey)) {
            playerPreparingRecipe.put(playerId, new CacheRecipeData(recipeKey, 2));
        } else if (!playerPreparingRecipe.isEmpty()) {
            playerPreparingRecipe.remove(playerId);
        }
    }

    public void removeRecipe(NamespacedKey key) {
        if (recipeFakeResultMap.remove(key) != null && !playerPreparingRecipe.isEmpty()) {
            playerPreparingRecipe.entrySet().removeIf(entry -> entry.getValue().recipeKey().equals(key));
        }
    }

    @EventHandler
    public void onPlayerCloseInvClearCache(InventoryCloseEvent event) {
        if (!playerPreparingRecipe.isEmpty()) {
            playerPreparingRecipe.remove(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onPlayerQuitClearCache(PlayerQuitEvent event) {
        if (!playerPreparingRecipe.isEmpty()) {
            playerPreparingRecipe.remove(event.getPlayer().getUniqueId());
        }
    }

    public Optional<ItemStack> getRecipeFakeResult(NamespacedKey recipeKey) {
        //该方法会在数据包的异步线程被调用,重载时recipeFakeResultMap会被清空,因此需要一步取值
        ItemStack fakeResult = recipeFakeResultMap.get(recipeKey);
        if (fakeResult == null) {
            return Optional.empty();
        }
        return Optional.of(fakeResult.clone());
    }

    /**
     * 零分配直取伪结果模板（不克隆、不装箱 Optional），供只读数据包监听器在 Netty 线程调用。
     * 调用方不得修改返回的 {@link ItemStack}。
     */
    public @Nullable ItemStack getRecipeFakeResultOrNull(NamespacedKey recipeKey) {
        if (recipeFakeResultMap.isEmpty()) {
            return null;
        }
        return recipeFakeResultMap.get(recipeKey);
    }

    public boolean hasFakeResult(NamespacedKey recipeKey) {
        return !recipeFakeResultMap.isEmpty() && recipeFakeResultMap.containsKey(recipeKey);
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifeCycle) {
        this.recipeFakeResultMap.clear();
        this.playerPreparingRecipe.clear();
    }

    public boolean supportFakeResult() {
        return supportFakeResult;
    }

    public void setSupportFakeResult(boolean supportFakeResult) {
        this.supportFakeResult = supportFakeResult;
    }

    public Optional<CacheRecipeData> getPlayerPreparingRecipe(UUID playerId) {
        return Optional.ofNullable(getPlayerPreparingRecipeOrNull(playerId));
    }

    /**
     * 零分配直取玩家当前伪结果缓存（不装箱 Optional），供 Netty 线程调用。
     */
    public @Nullable CacheRecipeData getPlayerPreparingRecipeOrNull(UUID playerId) {
        if (playerPreparingRecipe.isEmpty()) {
            return null;
        }
        return playerPreparingRecipe.get(playerId);
    }

    public record CacheRecipeData(
        @NotNull NamespacedKey recipeKey,
        int resultSlot
    ) {
    }

}
