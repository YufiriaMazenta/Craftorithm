package pers.yufiria.craftorithm.hook.item;

import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.neige.neigeitems.item.ItemInfo;
import pers.neige.neigeitems.manager.ItemManager;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class NeigeItemsItemProvider extends AbstractItemProvider {

    public static final NeigeItemsItemProvider INSTANCE = new NeigeItemsItemProvider();

    private NeigeItemsItemProvider() {
        super("neige_items");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        ItemInfo niItemInfo = ItemManager.INSTANCE.isNiItem(itemStack);
        return niItemInfo != null ? niItemInfo.getId() : null;
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        return ItemManager.INSTANCE.getItemStack(itemId);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId, @Nullable OfflinePlayer player) {
        return ItemManager.INSTANCE.getItemStack(itemId, player);
    }

}
