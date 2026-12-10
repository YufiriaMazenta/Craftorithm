package pers.yufiria.craftorithm.hook.item;

import github.saukiya.sxitem.SXItem;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class SXItemItemProvider extends AbstractItemProvider {

    public static final SXItemItemProvider INSTANCE = new SXItemItemProvider();

    private SXItemItemProvider() {
        super("sx_items");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        return SXItem.getItemManager().getItemKey(itemStack);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        return SXItem.getItemManager().getItem(itemId);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId, @Nullable OfflinePlayer player) {
        return SXItem.getItemManager().getItem(itemId, player);
    }

}
