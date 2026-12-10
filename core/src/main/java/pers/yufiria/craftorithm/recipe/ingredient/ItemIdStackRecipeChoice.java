package pers.yufiria.craftorithm.recipe.ingredient;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.ItemGroup;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.NamespacedItemId;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.item.exception.ItemNotFoundException;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 支持物品堆叠的配方材料,目前只有铁砧配方使用
 */
public class ItemIdStackRecipeChoice implements RecipeChoice, ItemIdIngredientMatcher {

    private final CompiledItemIdMatcher matcher;
    private final NamespacedItemId[] displayIds;
    private final int amount;
    /**
     * 该材料引用的物品组ID, 如tag:minecraft:planks或item_pack:my_pack, 非物品组材料为null
     */
    private final @Nullable String itemGroupId;

    public ItemIdStackRecipeChoice(Collection<NamespacedItemId> itemIds, int amount) {
        this(itemIds, amount, null);
    }

    public ItemIdStackRecipeChoice(Collection<NamespacedItemId> itemIds, int amount, @Nullable String itemGroupId) {
        if (itemIds == null || itemIds.isEmpty()) {
            throw new UnsupportedOperationException("ItemIds cannot be null or empty");
        }
        this.matcher = CompiledItemIdMatcher.ofItemIds(itemIds);
        this.displayIds = itemIds.toArray(NamespacedItemId[]::new);
        this.amount = amount;
        this.itemGroupId = itemGroupId;
    }

    private ItemIdStackRecipeChoice(
        CompiledItemIdMatcher matcher,
        NamespacedItemId[] displayIds,
        int amount,
        @Nullable String itemGroupId
    ) {
        this.matcher = matcher;
        this.displayIds = displayIds;
        this.amount = amount;
        this.itemGroupId = itemGroupId;
    }

    public CompiledItemIdMatcher compiledMatcher() {
        return matcher;
    }

    @Override
    public @NotNull ItemStack getItemStack() {
        //物品组材料使用构建出的物品组占位符作为展示物品
        if (itemGroupId != null) {
            Optional<ItemStack> itemGroupItem = ItemGroup.fromIngredientId(itemGroupId)
                .flatMap(ItemGroup::toPlaceholderItem);
            if (itemGroupItem.isPresent()) {
                ItemStack itemStack = itemGroupItem.get();
                itemStack.setAmount(amount);
                return itemStack;
            }
        }
        NamespacedItemId picked = displayIds.length == 1
            ? displayIds[0]
            : displayIds[ThreadLocalRandom.current().nextInt(displayIds.length)];
        NamespacedItemIdStack randomItemIdStack = new NamespacedItemIdStack(picked, amount);
        return ItemManager.INSTANCE.matchItem(randomItemIdStack)
            .orElseThrow(() -> new ItemNotFoundException("Item not found: " + randomItemIdStack));
    }

    @Override
    public @NotNull RecipeChoice clone() {
        return new ItemIdStackRecipeChoice(matcher, displayIds, amount, itemGroupId);
    }

    public int getUseAmount() {
        return amount;
    }

    @Override
    public boolean matches(@NotNull ItemStack item) {
        return matcher.matches(item);
    }

    @Override
    public boolean test(@NotNull ItemStack itemStack) {
        if (itemStack.getAmount() < amount) {
            return false;
        }
        return matcher.matches(itemStack);
    }

    @Override
    public Collection<NamespacedItemId> itemIds() {
        return matcher.itemIds();
    }

}
