package pers.yufiria.craftorithm.hook.item;

import com.ssomar.score.api.executableitems.ExecutableItemsAPI;
import com.ssomar.score.api.executableitems.config.ExecutableItemInterface;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

import java.util.Optional;

public final class ExecutableItemsItemProvider extends AbstractItemProvider {

    public static final ExecutableItemsItemProvider INSTANCE = new ExecutableItemsItemProvider();

    private ExecutableItemsItemProvider() {
        super("executableitems");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        Optional<ExecutableItemInterface> executableItemOpt = ExecutableItemsAPI.getExecutableItemsManager().getExecutableItem(itemStack);
        return executableItemOpt.map(ExecutableItemInterface::getId).orElse(null);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        return matchItem(itemId, null);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId, @Nullable OfflinePlayer player) {
        Optional<ExecutableItemInterface> executableItemOpt = ExecutableItemsAPI.getExecutableItemsManager().getExecutableItem(itemId);
        if (executableItemOpt.isEmpty()) {
            return null;
        }
        return executableItemOpt.get().buildItem(1, Optional.ofNullable(player == null ? null : player.getPlayer()));
    }

}
