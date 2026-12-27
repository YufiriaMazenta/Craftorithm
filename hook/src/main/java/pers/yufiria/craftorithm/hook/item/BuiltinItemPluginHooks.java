package pers.yufiria.craftorithm.hook.item;

import crypticlib.CrypticLibPlugin;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import org.bukkit.Bukkit;
import pers.yufiria.craftorithm.item.ItemProvider;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * 注册所有内置第三方物品插件挂钩
 * <p>
 * 通过延迟 {@link Supplier} 获取 {@link ItemProvider}，只在对应插件已启用并成功挂钩时才触发提供源类加载，
 * 避免未安装对应插件时加载其外部 API 类
 */
@LifecycleTaskConfig(schedules = @LifecycleSchedule(phase = LifecyclePhase.ENABLE))
public enum BuiltinItemPluginHooks implements LifecycleTask {

    INSTANCE;

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase phase) {
        register("AzureFlow", () -> AzureFlowItemProvider.INSTANCE);
        register("CraftEngine", () -> CraftEngineItemProvider.INSTANCE);
        register("CustomFishing", () -> CustomFishingItemProvider.INSTANCE);
        register("EcoItems", () -> EcoItemsItemProvider.INSTANCE);
        register("EmakiItem", () -> EmakiItemItemProvider.INSTANCE);
        register("ExecutableItems", () -> ExecutableItemsItemProvider.INSTANCE);
        register("ItemsAdder",
            () -> ItemsAdderItemProvider.INSTANCE,
            () -> ItemsAdderLoadState.INSTANCE.readyFuture()
        );
        register("MMOItems", () -> MMOItemsItemProvider.INSTANCE);
        register("MythicMobs", () -> MythicMobsItemProvider.INSTANCE);
        register("NeigeItems", () -> NeigeItemsItemProvider.INSTANCE);
        register("Nexo", () -> NexoItemProvider.INSTANCE);
        register("Oraxen", () -> OraxenItemProvider.INSTANCE);
        register("SX-Item", () -> SXItemItemProvider.INSTANCE);
        completeItemsAdderLoadStateIfLoaded();
    }

    /**
     * ItemsAdder 的监听器已由 {@code @EventListener} 自动注册，这里只在插件已启用时补一次状态检查
     */
    private static void completeItemsAdderLoadStateIfLoaded() {
        if (Bukkit.getPluginManager().isPluginEnabled("ItemsAdder")) {
            ItemsAdderLoadState.INSTANCE.completeIfLoaded();
        }
    }

    private static void register(String pluginName, Supplier<ItemProvider> providerSupplier) {
        register(pluginName, providerSupplier, () -> CompletableFuture.completedFuture(null));
    }

    private static void register(
        String pluginName,
        Supplier<ItemProvider> providerSupplier,
        Supplier<CompletableFuture<Void>> readinessSupplier
    ) {
        ItemPluginHookManager.INSTANCE.addItemPluginHook(
            new LazyItemPluginHook(pluginName, providerSupplier, readinessSupplier)
        );
    }

    private static final class LazyItemPluginHook implements ItemPluginHook {

        private final String pluginName;
        private final Supplier<ItemProvider> providerSupplier;
        private final Supplier<CompletableFuture<Void>> readinessSupplier;
        private volatile ItemProvider provider;

        private LazyItemPluginHook(
            String pluginName,
            Supplier<ItemProvider> providerSupplier,
            Supplier<CompletableFuture<Void>> readinessSupplier
        ) {
            this.pluginName = pluginName;
            this.providerSupplier = providerSupplier;
            this.readinessSupplier = readinessSupplier;
        }

        @Override
        public String pluginName() {
            return pluginName;
        }

        @Override
        public ItemProvider itemProvider() {
            ItemProvider current = provider;
            if (current == null) {
                current = providerSupplier.get();
                provider = current;
            }
            return current;
        }

        @Override
        public CompletableFuture<Void> pluginDataInitialized() {
            return readinessSupplier.get();
        }

    }

}
