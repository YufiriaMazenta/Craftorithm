package pers.yufiria.craftorithm.hook.item;

import crypticlib.CrypticLibPlugin;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleTask;
import pers.yufiria.craftorithm.hook.PluginHook;
import pers.yufiria.craftorithm.item.ItemProvider;

import java.util.concurrent.CompletableFuture;

public interface ItemPluginHook extends PluginHook, LifecycleTask {

    ItemProvider itemProvider();

    @Override
    default void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase phase) {
        ItemPluginHookManager.INSTANCE.addItemPluginHook(this);
    }

    /**
     * 插件的数据是否初始化完毕，用于处理一些异步加载数据的插件在插件第一次初始化时还没有加载完毕导致无法找到物品的情况
     * 默认为立即完成
     */
    default CompletableFuture<Void> pluginDataInitialized() {
        return CompletableFuture.completedFuture(null);
    }

}
