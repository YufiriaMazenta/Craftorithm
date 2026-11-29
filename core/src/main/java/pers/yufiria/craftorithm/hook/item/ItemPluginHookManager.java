package pers.yufiria.craftorithm.hook.item;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibPlugin;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.hook.PluginHook;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.util.LangUtils;

import pers.yufiria.craftorithm.item.ItemProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
                    ItemPluginHook itemPluginHooker = getItemPluginHook(hookPluginName);
                    if (itemPluginHooker == null) {
                        CrypticLib.warn("Unknown item plugin '" + hookPluginName + "'");
                        continue;
                    }
                    if (itemPluginHooker.hook()) {
                        providers.add(itemPluginHooker.itemProvider());
                        LangUtils.info(Languages.LOAD_HOOK_PLUGIN_SUCCESS, Map.of("<plugin>", hookPluginName));
                    }
                }
                ItemManager.INSTANCE.replaceItemProviders(providers);
            }
            case DISABLE -> {
                itemPluginHookMap.values().forEach(PluginHook::unhook);
                itemPluginHookMap.clear();
            }
        }

    }

    public void addItemPluginHook(ItemPluginHook hooker) {
        itemPluginHookMap.put(hooker.pluginName(), hooker);
    }

    public ItemPluginHook getItemPluginHook(String pluginName) {
        return itemPluginHookMap.get(pluginName);
    }

}
