package pers.yufiria.craftorithm.util;

import crypticlib.script.ScriptValue;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.NamespacedItemId;

public class ScriptUtils {

    public static ScriptValue resolveItemId(@Nullable ItemStack item) {
        if (item == null) return ScriptValue.nil();
        NamespacedItemId itemId = ItemManager.INSTANCE.matchItemIdOrVanillaRaw(item);
        return ScriptValue.of(itemId != null ? itemId.toString() : item.getType().getKey().toString());
    }

    public static ScriptValue resolveItemAmount(@Nullable ItemStack item) {
        if (item == null) return ScriptValue.of(0);
        return ScriptValue.of(item.getAmount());
    }

}
