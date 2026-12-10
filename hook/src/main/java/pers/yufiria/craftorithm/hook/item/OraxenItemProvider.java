package pers.yufiria.craftorithm.hook.item;

import io.th0rgal.oraxen.api.OraxenItems;
import io.th0rgal.oraxen.items.ItemUpdater;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class OraxenItemProvider extends AbstractItemProvider {

    public static final OraxenItemProvider INSTANCE = new OraxenItemProvider();

    private OraxenItemProvider() {
        super("oraxen");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        return OraxenItems.getIdByItem(itemStack);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        var builder = OraxenItems.getItemById(itemId);
        if (builder == null) {
            return null;
        }
        return ItemUpdater.updateItem(builder.build());
    }

}
