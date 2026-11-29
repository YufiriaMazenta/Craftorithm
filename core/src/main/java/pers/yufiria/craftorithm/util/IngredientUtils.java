package pers.yufiria.craftorithm.util;

import crypticlib.util.ItemHelper;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.recipe.ingredient.CustomRecipeChoice;

import java.lang.reflect.Field;
import java.util.*;

public class IngredientUtils {
    static final Map<NamespacedKey, Tag<Material>> ITEMS_TAGS = new HashMap<>();
    static final Map<NamespacedKey, Tag<Material>> BLOCKS_TAGS = new HashMap<>();
    static final Set<NamespacedKey> ALL_TAG_KEYS;

    static {
        Iterable<Tag<Material>> blocksTags = Bukkit.getTags("blocks", Material.class);
        for (Tag<Material> blocksTag : blocksTags) {
            BLOCKS_TAGS.put(blocksTag.getKey(), blocksTag);
        }

        Iterable<Tag<Material>> itemsTags = Bukkit.getTags("items", Material.class);
        for (Tag<Material> itemsTag : itemsTags) {
            ITEMS_TAGS.put(itemsTag.getKey(), itemsTag);
        }

        Set<NamespacedKey> tagKeys = new HashSet<>(BLOCKS_TAGS.keySet());
        tagKeys.addAll(ITEMS_TAGS.keySet());
        ALL_TAG_KEYS = Collections.unmodifiableSet(tagKeys);
    }

    public static Optional<Tag<Material>> getTag(String tagKeyStr) {
        if (tagKeyStr.contains(":")) {
            NamespacedKey tagKey = NamespacedKey.fromString(tagKeyStr);
            return Optional.ofNullable(getTag(tagKey));
        }
        //兼容旧版写法, 也就是直接在Tag里反射
        String upperTagKey = tagKeyStr.toUpperCase(Locale.ROOT);
        Tag<Material> reflectTag;
        try {
            Field field = Tag.class.getField(upperTagKey);
            reflectTag = (Tag<Material>) field.get(null);
            return Optional.ofNullable(reflectTag);
        } catch (NoSuchFieldException | IllegalAccessException ignored) {
        }
        NamespacedKey tagKey = NamespacedKey.fromString(tagKeyStr);
        return Optional.ofNullable(getTag(tagKey));
    }

    private static @Nullable Tag<Material> getTag(NamespacedKey tagKey) {
        if (ITEMS_TAGS.containsKey(tagKey)) {
            return ITEMS_TAGS.get(tagKey);
        }
        if (BLOCKS_TAGS.containsKey(tagKey)) {
            return BLOCKS_TAGS.get(tagKey);
        }
        return null;
    }

    public static Set<NamespacedKey> allTagKeys() {
        return ALL_TAG_KEYS;
    }

    public static RecipeChoice getBukkitChoice(RecipeChoice recipeChoice) {
        if (recipeChoice instanceof CustomRecipeChoice customRecipeChoice) {
            RecipeChoice bukkitChoice = customRecipeChoice.bukkitChoice();
            return getBukkitChoice(bukkitChoice);
        }
        return recipeChoice;
    }

    public static boolean testOptionalChoice(Optional<RecipeChoice> choice, ItemStack inputItem) {
        Optional<Boolean> result = choice.map(ingredient -> ingredient.test(inputItem));
        return result.orElseGet(() -> ItemHelper.isAir(inputItem));
    }

    /**
     * 二分图匹配
     * 用于无序配方判断材料是否足够
     *
     * @param items
     * @param choices
     * @return
     */
    @ApiStatus.Internal
    public static boolean matchItemsToChoices(
        List<ItemStack> items,
        List<RecipeChoice> choices
    ) {
        if (items.size() > choices.size()) return false;
        boolean[][] matches = new boolean[items.size()][choices.size()];
        int[] assignedItem = new int[choices.size()];
        Arrays.fill(assignedItem, -1);
        for (int item = 0; item < items.size(); item++) {
            for (int choice = 0; choice < choices.size(); choice++) {
                matches[item][choice] = choices.get(choice).test(items.get(item));
            }
            if (!assignChoice(item, matches, assignedItem, new boolean[choices.size()])) return false;
        }
        return true;
    }

    // Reassign earlier items along an augmenting path so overlapping choices remain interchangeable.
    private static boolean assignChoice(int item, boolean[][] matches, int[] assignedItem, boolean[] visited) {
        for (int choice = 0; choice < assignedItem.length; choice++) {
            if (visited[choice] || !matches[item][choice]) continue;
            visited[choice] = true;
            if (assignedItem[choice] < 0 || assignChoice(assignedItem[choice], matches, assignedItem, visited)) {
                assignedItem[choice] = item;
                return true;
            }
        }
        return false;
    }
}
