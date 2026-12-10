package pers.yufiria.craftorithm.hook.item;

import emaki.jiuwu.craft.corelib.api.contract.EmakiResult;
import emaki.jiuwu.craft.item.api.EmakiItemApi;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.AbstractItemProvider;

public final class EmakiItemItemProvider extends AbstractItemProvider {

    public static final EmakiItemItemProvider INSTANCE = new EmakiItemItemProvider();

    private EmakiItemItemProvider() {
        super("emakiitem");
    }

    @Override
    protected @Nullable String resolveRawItemId(@NotNull ItemStack itemStack) {
        EmakiResult<String> identify = EmakiItemApi.catalog().identify(itemStack);
        if (!identify.isSuccess()) {
            return null;
        }
        return switch (identify) {
            case EmakiResult.Success<String>(String definitionId) -> definitionId;
            case EmakiResult.Partial<String>(String definitionId, String reasonKey) -> definitionId;
            default -> null;
        };
    }

    @Override
    public @Nullable ItemStack matchItem(String itemId) {
        EmakiResult<ItemStack> result = EmakiItemApi.operations().create(itemId, 1);
        return switch (result) {
            case EmakiResult.Success<ItemStack>(ItemStack stack) -> stack;
            case EmakiResult.Partial<ItemStack>(ItemStack stack, String ignored) -> stack;
            default -> null;
        };
    }

}
