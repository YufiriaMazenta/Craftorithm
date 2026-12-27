package pers.yufiria.craftorithm.hook.item;

import crypticlib.CrypticLib;
import crypticlib.listener.EventListener;
import dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent;
import dev.lone.itemsadder.api.ItemsAdder;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.concurrent.CompletableFuture;

/**
 * ItemsAdder 物品数据加载状态
 * <p>
 * 监听 ItemsAdderLoadDataEvent（异步事件）标记就绪，供首次加载配方时等待
 * 监听器由 {@link EventListener} 在插件启用时自动注册，无需手动注册
 */
@EventListener
public enum ItemsAdderLoadState implements Listener {

    INSTANCE;

    private final CompletableFuture<Void> readyFuture = new CompletableFuture<>();

    /**
     * @return ItemsAdder 物品数据就绪的信号
     */
    public CompletableFuture<Void> readyFuture() {
        return readyFuture;
    }

    /**
     * 事件可能在监听器注册前已经触发过，用旧API补一次状态检查
     */
    public void completeIfLoaded() {
        if (isItemsLoaded()) {
            readyFuture.complete(null);
        }
    }

    @EventHandler
    public void onLoadData(ItemsAdderLoadDataEvent event) {
        readyFuture.complete(null);
    }

    @SuppressWarnings("deprecation")
    private static boolean isItemsLoaded() {
        try {
            return ItemsAdder.areItemsLoaded();
        } catch (Throwable throwable) {
            CrypticLib.debug("Failed to check whether ItemsAdder items are loaded", throwable);
            return false;
        }
    }

}
