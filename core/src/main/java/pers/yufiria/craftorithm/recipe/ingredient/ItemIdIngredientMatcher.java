package pers.yufiria.craftorithm.recipe.ingredient;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.ItemProvider;
import pers.yufiria.craftorithm.item.NamespacedItemId;

import java.util.Collection;

/**
 * 配方材料匹配器
 */
public interface ItemIdIngredientMatcher {

    Collection<NamespacedItemId> itemIds();

    default boolean matches(@NotNull ItemStack item) {
        if (item.getAmount() <= 0) {
            return false;
        }
        Material type = item.getType();
        if (CompiledItemIdMatcher.isAirMaterial(type)) {
            return false;
        }
        if (!item.hasItemMeta()) {
            return itemIds().contains(NamespacedItemId.fromMaterial(type));
        }
        if (PluginConfigs.INGREDIENT_TRY_ALL_POSSIBLE_ITEM_ID.value()) {
            //逐个物品源尝试并提前退出, 是否已有物品源认领了这个物品
            boolean claimed = false;
            ItemProvider[] providers = ItemManager.INSTANCE.itemProviderArray();
            for (int i = 0; i < providers.length; i++) {
                ItemProvider itemProvider = providers[i];
                NamespacedItemId itemId;
                try {
                    itemId = itemProvider.matchItemId(item);
                } catch (Throwable t) {
                    itemProvider.logError(t);
                    continue;
                }
                if (itemId == null) {
                    continue;
                }
                claimed = true;
                if (itemIds().contains(itemId)) {
                    return true;
                }
            }
            //物品已被物品源认领时不能回退为原版物品, 否则自定义物品会顶替其基础材质参与原版材料匹配
            if (claimed) {
                return false;
            }
            return itemIds().contains(NamespacedItemId.fromMaterial(type));
        } else {
            NamespacedItemId itemId = ItemManager.INSTANCE.matchItemIdOrVanillaRaw(item);
            return itemId != null && itemIds().contains(itemId);
        }
    }

}
