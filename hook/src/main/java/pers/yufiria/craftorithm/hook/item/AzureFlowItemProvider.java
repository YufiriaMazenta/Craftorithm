package pers.yufiria.craftorithm.hook.item;

import io.rokuko.azureflow.api.AzureFlowAPI;
import io.rokuko.azureflow.features.item.AzureFlowItem;
import io.rokuko.azureflow.features.item.factory.AzureFlowItemFactory;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class AzureFlowItemProvider extends AbstractItemProvider {

    public static final AzureFlowItemProvider INSTANCE = new AzureFlowItemProvider();

    private AzureFlowItemProvider() {
        super("azureflow");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        AzureFlowItem azureFlowItem = AzureFlowAPI.toItem(itemStack);
        return azureFlowItem != null ? azureFlowItem.getUuid() : null;
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        return matchItem(itemId, null);
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId, @Nullable OfflinePlayer player) {
        AzureFlowItemFactory factory = AzureFlowAPI.getFactory(itemId);
        if (factory == null) {
            return null;
        }
        AzureFlowItem azureFlowItem = factory.build();
        if (player == null) {
            return azureFlowItem.staticItemStack();
        }
        return azureFlowItem.virtualItemStack(player.getPlayer());
    }

}
