package pers.yufiria.craftorithm.hook.item;

import crypticlib.CrypticLibPlugin;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleTask;
import org.jetbrains.annotations.NotNull;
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
     *
     * @return 数据就绪信号, 首次加载会等待其完成后才开始
     */
    default @NotNull CompletableFuture<Void> pluginDataInitialized() {
        return CompletableFuture.completedFuture(null);
    }

}
