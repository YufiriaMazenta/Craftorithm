package pers.yufiria.craftorithm.hook.item;

import net.momirealms.customfishing.api.BukkitCustomFishingPlugin;
import net.momirealms.customfishing.api.mechanic.context.Context;
import net.momirealms.customfishing.api.mechanic.context.ContextKeys;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class CustomFishingItemProvider extends AbstractItemProvider {

    public static final CustomFishingItemProvider INSTANCE = new CustomFishingItemProvider();

    private CustomFishingItemProvider() {
        super("custom_fishing");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        return BukkitCustomFishingPlugin.getInstance().getItemManager().getCustomFishingItemID(itemStack);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        return matchItem(itemId, null);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId, @Nullable OfflinePlayer player) {
        Player bukkitPlayer = player instanceof Player onlinePlayer ? onlinePlayer : null;
        Context<Player> context = Context.player(bukkitPlayer).arg(ContextKeys.ID, itemId);
        return BukkitCustomFishingPlugin.getInstance().getItemManager().buildAny(context, "CustomFishing:" + itemId);
    }

}
