package pers.yufiria.craftorithm.hook.item;

import net.momirealms.craftengine.bukkit.api.CraftEngineItems;
import net.momirealms.craftengine.bukkit.item.BukkitItemDefinition;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class CraftEngineItemProvider extends AbstractItemProvider {

    public static final CraftEngineItemProvider INSTANCE = new CraftEngineItemProvider();

    private CraftEngineItemProvider() {
        super("craft_engine");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        Key craftEngineItemId = CraftEngineItems.getCustomItemId(itemStack);
        return craftEngineItemId != null ? craftEngineItemId.asString() : null;
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        return matchItem(itemId, null);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId, @Nullable OfflinePlayer player) {
        BukkitItemDefinition craftEngineItem = CraftEngineItems.byId(itemId);
        if (craftEngineItem == null) {
            return null;
        }
        if (player instanceof Player bukkitPlayer) {
            return craftEngineItem.buildBukkitItem(bukkitPlayer);
        }
        return craftEngineItem.buildBukkitItem();
    }

}
