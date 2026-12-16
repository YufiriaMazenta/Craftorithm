package pers.yufiria.craftorithm.hook.item;

import crypticlib.listener.EventListener;
import dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent;
import dev.lone.itemsadder.api.ItemsAdder;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import pers.yufiria.craftorithm.Craftorithm;

import java.util.concurrent.CompletableFuture;

/**
 * ItemsAdder 物品数据加载状态
 * <p>
 * 监听 ItemsAdderLoadDataEvent（异步事件）标记就绪，供首次加载配方时等待
 */
@EventListener
public enum ItemsAdderLoadState implements Listener {

    INSTANCE;
    private final CompletableFuture<Void> readyFuture = new CompletableFuture<>();

    public void register() {
        Bukkit.getPluginManager().registerEvents(this, Craftorithm.instance());
        if (isItemsLoaded()) {
            readyFuture.complete(null);
        }
    }

    public CompletableFuture<Void> readyFuture() {
        return readyFuture;
    }

    @EventHandler
    public void onLoadData(ItemsAdderLoadDataEvent event) {
        readyFuture.complete(null);
    }

    @SuppressWarnings("deprecation")
    private static boolean isItemsLoaded() {
        try {
            //事件可能在监听器注册前已经触发过，用旧API补一次状态检查
            return ItemsAdder.areItemsLoaded();
        } catch (Throwable throwable) {
            return false;
        }
    }

}
