package pers.yufiria.craftorithm.hook.packetevents;

import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import pers.yufiria.craftorithm.fakeresult.FakeResultDataHandler;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public enum FakeResultPreviewPacketListener implements PacketListener {

    INSTANCE;

    private static final int MAX_CONVERSION_CACHE_SIZE = 1024;

    private record CachedPeItem(
        ItemStack source,
        com.github.retrooper.packetevents.protocol.item.ItemStack converted
    ) {
    }

    private final Map<NamespacedKey, CachedPeItem> conversionCache = new ConcurrentHashMap<>();

    public void clearCache() {
        conversionCache.clear();
    }

    private com.github.retrooper.packetevents.protocol.item.ItemStack toPacketItem(
        NamespacedKey recipeKey,
        ItemStack fakeResult
    ) {
        CachedPeItem cached = conversionCache.get(recipeKey);
        if (cached != null && cached.source() == fakeResult) {
            return cached.converted().copy();
        }
        com.github.retrooper.packetevents.protocol.item.ItemStack converted = SpigotConversionUtil.fromBukkitItemStack(fakeResult);
        if (conversionCache.size() >= MAX_CONVERSION_CACHE_SIZE) {
            conversionCache.clear();
        }
        conversionCache.put(recipeKey, new CachedPeItem(fakeResult, converted));
        return converted.copy();
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        var packetType = event.getPacketType();
        if (packetType != PacketType.Play.Server.SET_SLOT && packetType != PacketType.Play.Server.WINDOW_ITEMS) {
            return;
        }

        User user = event.getUser();
        UUID uuid = user.getUUID();
        if (uuid == null) {
            //这个地方千万不能去掉,不然启动时因为没有玩家会报错
            return;
        }

        FakeResultDataHandler.CacheRecipeData cacheRecipeData = FakeResultDataHandler.INSTANCE.getPlayerPreparingRecipeOrNull(uuid);
        if (cacheRecipeData == null) {
            return;
        }
        NamespacedKey recipeKey = cacheRecipeData.recipeKey();

        ItemStack fakeResult = FakeResultDataHandler.INSTANCE.getRecipeFakeResultOrNull(recipeKey);
        if (fakeResult == null) {
            return;
        }
        int resultSlot = cacheRecipeData.resultSlot();
        if (packetType == PacketType.Play.Server.SET_SLOT) {
            WrapperPlayServerSetSlot packet = new WrapperPlayServerSetSlot(event);
            if (packet.getSlot() != resultSlot) {
                return;
            }
            packet.setItem(toPacketItem(recipeKey, fakeResult));
        } else {
            WrapperPlayServerWindowItems packet = new WrapperPlayServerWindowItems(event);
            List<com.github.retrooper.packetevents.protocol.item.ItemStack> items = packet.getItems();
            if (resultSlot < 0 || resultSlot >= items.size()) {
                return;
            }
            items.set(resultSlot, toPacketItem(recipeKey, fakeResult));
            packet.setItems(items);
        }
        event.markForReEncode(true);
    }
}
