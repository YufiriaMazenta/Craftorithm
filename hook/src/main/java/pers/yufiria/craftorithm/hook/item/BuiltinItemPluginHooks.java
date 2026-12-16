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
        register(new LazyItemPluginHook("ItemsAdder",
            () -> ItemsAdderItemProvider.INSTANCE
        ) {
            @Override
            public CompletableFuture<Void> pluginDataInitialized() {
                return ItemsAdderLoadState.INSTANCE.readyFuture();
            }
        });
        register("MMOItems", () -> MMOItemsItemProvider.INSTANCE);
        register("MythicMobs", () -> MythicMobsItemProvider.INSTANCE);
        register("NeigeItems", () -> NeigeItemsItemProvider.INSTANCE);
        register("Nexo", () -> NexoItemProvider.INSTANCE);
        register("Oraxen", () -> OraxenItemProvider.INSTANCE);
        register("SX-Item", () -> SXItemItemProvider.INSTANCE);
        if (Bukkit.getPluginManager().getPlugin("ItemsAdder") != null) {
            ItemsAdderLoadState.INSTANCE.register();
        }
    }

    private static void register(String pluginName, Supplier<ItemProvider> providerSupplier) {
        ItemPluginHookManager.INSTANCE.addItemPluginHook(new LazyItemPluginHook(pluginName, providerSupplier));
    }

    private static void register(ItemPluginHook itemPluginHook) {
        ItemPluginHookManager.INSTANCE.addItemPluginHook(itemPluginHook);
    }

    private static class LazyItemPluginHook implements ItemPluginHook {

        private final String pluginName;
        private final Supplier<ItemProvider> providerSupplier;
        private volatile ItemProvider provider;

        private LazyItemPluginHook(String pluginName, Supplier<ItemProvider> providerSupplier) {
            this.pluginName = pluginName;
            this.providerSupplier = providerSupplier;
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

    }

}
