package pers.yufiria.craftorithm.hook.item;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibPlugin;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.hook.PluginHook;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.ItemProvider;
import pers.yufiria.craftorithm.util.LangUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进行物品插件挂钩的管理器
 */
@LifecycleTaskConfig(
    schedules = {
        @LifecycleSchedule(phase = LifecyclePhase.RELOAD),
        @LifecycleSchedule(phase = LifecyclePhase.DISABLE)
    }
)
public enum ItemPluginHookManager implements LifecycleTask {

    INSTANCE;
    private final Map<String, ItemPluginHook> itemPluginHookMap = new ConcurrentHashMap<>();

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifeCycle) {
        switch (lifeCycle) {
            case RELOAD -> {
                for (ItemPluginHook itemPluginHook : itemPluginHookMap.values()) {
                    itemPluginHook.unhook();
                }
                List<ItemProvider> providers = new ArrayList<>();
                for (String hookPluginName : PluginConfigs.ITEM_PLUGIN_HOOK_PRIORITY.value()) {
                    ItemPluginHook itemPluginHook = resolveItemPluginHook(hookPluginName);
                    if (itemPluginHook == null || !itemPluginHook.hook()) {
                        continue;
                    }
                    providers.add(itemPluginHook.itemProvider());
                    LangUtils.info(Languages.LOAD_HOOK_PLUGIN_SUCCESS, Map.of("<plugin>", hookPluginName));
                }
                ItemManager.INSTANCE.replaceItemProviders(providers);
            }
            case DISABLE -> {
                itemPluginHookMap.values().forEach(PluginHook::unhook);
                itemPluginHookMap.clear();
            }
        }

    }

    public void addItemPluginHook(ItemPluginHook hook) {
        itemPluginHookMap.put(hook.pluginName(), hook);
    }

    public ItemPluginHook getItemPluginHook(String pluginName) {
        return itemPluginHookMap.get(pluginName);
    }

    /**
     * 按插件名获取已注册的物品插件挂钩, 未注册过的插件名会告警
     *
     * @param pluginName 物品插件名
     * @return 对应的挂钩, 未注册时为null
     */
    private @Nullable ItemPluginHook resolveItemPluginHook(String pluginName) {
        ItemPluginHook itemPluginHook = getItemPluginHook(pluginName);
        if (itemPluginHook == null) {
            CrypticLib.warn("Unknown item plugin '" + pluginName + "'");
        }
        return itemPluginHook;
    }

    /**
     * 获取本次会参与挂钩且已启用的物品插件的就绪信号
     * <p>
     * 此处只探测插件是否启用而不调用 {@link ItemPluginHook#hook()}, 避免挂钩逻辑在首次重载前被重复执行
     *
     * @return 物品插件的数据就绪信号
     */
    public ItemHookReadiness itemHookReadiness() {
        Map<String, CompletableFuture<Void>> futures = new LinkedHashMap<>();
        for (String hookPluginName : PluginConfigs.ITEM_PLUGIN_HOOK_PRIORITY.value()) {
            ItemPluginHook itemPluginHook = resolveItemPluginHook(hookPluginName);
            if (itemPluginHook == null || !itemPluginHook.isPluginEnabled()) {
                continue;
            }
            try {
                CompletableFuture<Void> initializedFuture = itemPluginHook.pluginDataInitialized();
                if (initializedFuture == null) {
                    //接口约定不为null, 这里只防御第三方实现的违约, 视为已就绪
                    CrypticLib.warn("Item plugin '" + hookPluginName + "' returned a null data initialized future, treat it as ready");
                    continue;
                }
                futures.put(hookPluginName, initializedFuture);
            } catch (Throwable throwable) {
                CrypticLib.warn("Failed to get plugin data initialized future of " + hookPluginName, throwable);
            }
        }
        return new ItemHookReadiness(futures);
    }

    /**
     * 物品插件的数据就绪信号, 未就绪名单在创建时就已确定
     */
    public static final class ItemHookReadiness {

        private final Map<String, CompletableFuture<Void>> futures;
        private final List<String> unreadyPluginNames;

        private ItemHookReadiness(Map<String, CompletableFuture<Void>> futures) {
            this.futures = Collections.unmodifiableMap(new LinkedHashMap<>(futures));
            List<String> unreadyNames = new ArrayList<>();
            for (Map.Entry<String, CompletableFuture<Void>> entry : this.futures.entrySet()) {
                if (!entry.getValue().isDone()) {
                    unreadyNames.add(entry.getKey());
                }
            }
            this.unreadyPluginNames = Collections.unmodifiableList(unreadyNames);
        }

        /**
         * @return 所有物品插件数据就绪的信号
         */
        public CompletableFuture<Void> all() {
            return CompletableFuture.allOf(futures.values().toArray(CompletableFuture[]::new));
        }

        /**
         * @return 开始等待时数据尚未就绪的物品插件名
         */
        public List<String> unreadyPluginNames() {
            return unreadyPluginNames;
        }

    }

}
