package pers.yufiria.craftorithm.hook.item;

import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class NexoItemProvider extends AbstractItemProvider {

    public static final NexoItemProvider INSTANCE = new NexoItemProvider();

    private NexoItemProvider() {
        super("nexo");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        return NexoItems.idFromItem(itemStack);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemName) {
        ItemBuilder itemBuilder = NexoItems.itemFromId(itemName);
        return itemBuilder != null ? itemBuilder.build() : null;
    }

}