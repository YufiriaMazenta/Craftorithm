package pers.yufiria.craftorithm.hook.item;

import io.lumine.mythic.bukkit.BukkitAdapter;
import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.items.MythicItem;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

import java.util.Optional;

public final class MythicMobsItemProvider extends AbstractItemProvider {

    public static final MythicMobsItemProvider INSTANCE = new MythicMobsItemProvider();

    private MythicMobsItemProvider() {
        super("mythic_mobs");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        return MythicBukkit.inst().getItemManager().getMythicTypeFromItem(itemStack);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        Optional<MythicItem> itemOptional = MythicBukkit.inst().getItemManager().getItem(itemId);
        if (itemOptional.isEmpty()) {
            return null;
        }
        MythicItem mythicItem = itemOptional.get();
        return BukkitAdapter.adapt(mythicItem.generateItemStack(mythicItem.getAmount()));
    }

}
