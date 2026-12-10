package pers.yufiria.craftorithm.hook.item;

import com.willfp.ecoitems.items.EcoItem;
import com.willfp.ecoitems.items.EcoItems;
import com.willfp.ecoitems.items.ItemUtilsKt;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class EcoItemsItemProvider extends AbstractItemProvider {

    public static final EcoItemsItemProvider INSTANCE = new EcoItemsItemProvider();

    private EcoItemsItemProvider() {
        super("ecoitems");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        EcoItem ecoItem = ItemUtilsKt.getEcoItem(itemStack);
        return ecoItem != null ? ecoItem.getID() : null;
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        EcoItem ecoItem = EcoItems.INSTANCE.getByID(itemId);
        return ecoItem != null ? ecoItem.getItemStack() : null;
    }

}
