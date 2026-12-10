package pers.yufiria.craftorithm.recipe.ingredient;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.ItemGroup;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.NamespacedItemId;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;

import java.util.*;

public class ItemIdRecipeChoice implements CustomRecipeChoice, ItemIdIngredientMatcher {

    private final RecipeChoice bukkitChoice;
    private final CompiledItemIdMatcher matcher;
    /**
     * 该材料引用的物品组ID, 如tag:minecraft:planks或item_pack:my_pack, 非物品组材料为null
     */
    private final @Nullable String itemGroupId;

    public ItemIdRecipeChoice(RecipeChoice bukkitChoice) {
        this(bukkitChoice, null);
    }

    public ItemIdRecipeChoice(RecipeChoice bukkitChoice, @Nullable String itemGroupId) {
        this(bukkitChoice, itemGroupId, resolveMatcher(bukkitChoice));
    }

    /**
     * 复用已编译匹配器的构造, 供 {@link #clone()} 与解析器直接构造使用。
     * matcher 完全不可变, 可以直接共享
     */
    ItemIdRecipeChoice(RecipeChoice bukkitChoice, @Nullable String itemGroupId, CompiledItemIdMatcher matcher) {
        this.bukkitChoice = bukkitChoice;
        this.itemGroupId = itemGroupId;
        this.matcher = matcher;
    }

    private static CompiledItemIdMatcher resolveMatcher(RecipeChoice bukkitChoice) {
        if (bukkitChoice instanceof MaterialChoice materialChoice) {
            return CompiledItemIdMatcher.ofMaterials(materialChoice.getChoices());
        } else if (bukkitChoice instanceof ExactChoice exactChoice) {
            List<ItemStack> choices = exactChoice.getChoices();
            List<NamespacedItemId> ids = new ArrayList<>(choices.size());
            for (ItemStack item : choices) {
                NamespacedItemIdStack namespacedItemIdStack = ItemManager.INSTANCE.matchItemIdOrCreate(item, true);
                ids.add(Objects.requireNonNull(namespacedItemIdStack).itemId());
            }
            return CompiledItemIdMatcher.ofItemIds(ids);
        } else {
            throw new IllegalArgumentException("Cannot use " + bukkitChoice.getClass().getName() + " as a bukkit recipe choice");
        }
    }

    @Override
    public RecipeChoice bukkitChoice() {
        return bukkitChoice;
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
                return itemGroupItem.get();
            }
        }
        return bukkitChoice.getItemStack();
    }

    @Override
    public @NotNull RecipeChoice clone() {
        return new ItemIdRecipeChoice(
            bukkitChoice.clone(),
            itemGroupId,
            matcher
        );
    }

    @Override
    public boolean matches(@NotNull ItemStack item) {
        return matcher.matches(item);
    }

    @Override
    public boolean test(@NotNull ItemStack itemStack) {
        return matcher.matches(itemStack);
    }

    @Override
    public Collection<NamespacedItemId> itemIds() {
        return matcher.itemIds();
    }

}
