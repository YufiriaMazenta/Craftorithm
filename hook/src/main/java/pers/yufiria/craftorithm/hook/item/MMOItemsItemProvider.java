package pers.yufiria.craftorithm.hook.item;

import io.lumine.mythic.lib.api.item.NBTItem;
import net.Indyuce.mmoitems.MMOItems;
import net.Indyuce.mmoitems.api.Type;
import net.Indyuce.mmoitems.api.item.mmoitem.MMOItem;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class MMOItemsItemProvider extends AbstractItemProvider {

    public static final MMOItemsItemProvider INSTANCE = new MMOItemsItemProvider();

    private MMOItemsItemProvider() {
        super("mmoitems");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        NBTItem nbtItem = NBTItem.get(itemStack);
        if (!nbtItem.hasType()) {
            return null;
        }
        return nbtItem.getType() + ":" + nbtItem.getString("MMOITEMS_ITEM_ID");
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        int index = itemId.indexOf(':');
        if (index == -1) {
            return null;
        }
        String type = itemId.substring(0, index);
        String id = itemId.substring(index + 1);
        Type itemType = MMOItems.plugin.getTypes().get(type);
        if (itemType == null) {
            return null;
        }
        MMOItem mmoItem = MMOItems.plugin.getMMOItem(itemType, id);
        return mmoItem != null ? mmoItem.newBuilder().buildSilently() : null;
    }

}
