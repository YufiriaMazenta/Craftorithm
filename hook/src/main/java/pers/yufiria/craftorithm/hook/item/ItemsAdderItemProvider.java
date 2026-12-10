package pers.yufiria.craftorithm.hook.item;

import dev.lone.itemsadder.api.CustomStack;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class ItemsAdderItemProvider extends AbstractItemProvider {

    public static final ItemsAdderItemProvider INSTANCE = new ItemsAdderItemProvider();

    private ItemsAdderItemProvider() {
        super("items_adder");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        CustomStack customStack = CustomStack.byItemStack(itemStack);
        return customStack != null ? customStack.getNamespacedID() : null;
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        CustomStack customStack = CustomStack.getInstance(itemId);
        return customStack != null ? customStack.getItemStack() : null;
    }

}
