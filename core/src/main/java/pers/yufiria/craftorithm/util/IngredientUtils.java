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
import java.util.concurrent.ConcurrentHashMap;

public class IngredientUtils {

    private static final Object NULL_TAG_SENTINEL = new Object();
    private static final Map<String, Object> REFLECT_TAG_CACHE = new ConcurrentHashMap<>();

    /**
     * 延迟加载原版标签缓存, 避免静态初始化强依赖 Bukkit.getTags (便于无服务端单测)
     */
    private static final class TagCache {
        static final Map<NamespacedKey, Tag<Material>> ITEMS_TAGS;
        static final Map<NamespacedKey, Tag<Material>> BLOCKS_TAGS;
        static final Set<NamespacedKey> ALL_TAG_KEYS;
        static final List<String> ALL_TAG_KEY_STRINGS;

        static {
            Map<NamespacedKey, Tag<Material>> blocks = new HashMap<>();
            for (Tag<Material> blocksTag : Bukkit.getTags("blocks", Material.class)) {
                blocks.put(blocksTag.getKey(), blocksTag);
            }
            BLOCKS_TAGS = blocks;

            Map<NamespacedKey, Tag<Material>> items = new HashMap<>();
            for (Tag<Material> itemsTag : Bukkit.getTags("items", Material.class)) {
                items.put(itemsTag.getKey(), itemsTag);
            }
            ITEMS_TAGS = items;

            Set<NamespacedKey> tagKeys = HashSet.newHashSet(blocks.size() + items.size());
            tagKeys.addAll(blocks.keySet());
            tagKeys.addAll(items.keySet());
            ALL_TAG_KEYS = Collections.unmodifiableSet(tagKeys);

            List<String> keyStrings = new ArrayList<>(tagKeys.size());
            for (NamespacedKey key : tagKeys) {
                keyStrings.add(key.asString());
            }
            ALL_TAG_KEY_STRINGS = Collections.unmodifiableList(keyStrings);
        }
    }

    public static Optional<Tag<Material>> getTag(String tagKeyStr) {
        if (tagKeyStr.indexOf(':') >= 0) {
            return Optional.ofNullable(getTag(NamespacedKey.fromString(tagKeyStr)));
        }
        //兼容旧版写法, 也就是直接在Tag里反射, 命中/未命中均缓存避免重复反射
        String upperTagKey = tagKeyStr.toUpperCase(Locale.ROOT);
        Object cached = REFLECT_TAG_CACHE.computeIfAbsent(upperTagKey, IngredientUtils::reflectTagField);
        if (cached != NULL_TAG_SENTINEL) {
            @SuppressWarnings("unchecked")
            Tag<Material> reflectTag = (Tag<Material>) cached;
            return Optional.of(reflectTag);
        }
        return Optional.ofNullable(getTag(NamespacedKey.fromString(tagKeyStr)));
    }

    private static Object reflectTagField(String upperTagKey) {
        try {
            Field field = Tag.class.getField(upperTagKey);
            Object value = field.get(null);
            return value != null ? value : NULL_TAG_SENTINEL;
        } catch (NoSuchFieldException | IllegalAccessException ignored) {
            return NULL_TAG_SENTINEL;
        }
    }

    private static @Nullable Tag<Material> getTag(@Nullable NamespacedKey tagKey) {
        if (tagKey == null) {
            return null;
        }
        Tag<Material> itemTag = TagCache.ITEMS_TAGS.get(tagKey);
        return itemTag != null ? itemTag : TagCache.BLOCKS_TAGS.get(tagKey);
    }

    public static Set<NamespacedKey> allTagKeys() {
        return TagCache.ALL_TAG_KEYS;
    }

    public static List<String> allTagKeyStrings() {
        return TagCache.ALL_TAG_KEY_STRINGS;
    }

    public static RecipeChoice getBukkitChoice(RecipeChoice recipeChoice) {
        while (recipeChoice instanceof CustomRecipeChoice customRecipeChoice) {
            recipeChoice = customRecipeChoice.bukkitChoice();
        }
        return recipeChoice;
    }

    public static boolean testChoice(@Nullable RecipeChoice choice, ItemStack inputItem) {
        return choice != null ? choice.test(inputItem) : ItemHelper.isAir(inputItem);
    }

    public static boolean testOptionalChoice(Optional<RecipeChoice> choice, ItemStack inputItem) {
        return choice.isPresent() ? choice.get().test(inputItem) : ItemHelper.isAir(inputItem);
    }

    /**
     * 二分图匹配
     * 用于无序配方判断材料是否足够
     *
     * @param items   输入物品列表
     * @param choices 配方材料选择列表
     * @return 是否存在满足所有输入物品的完美匹配
     */
    @ApiStatus.Internal
    public static boolean matchItemsToChoices(
        List<ItemStack> items,
        List<RecipeChoice> choices
    ) {
        int itemCount = items.size();
        int choiceCount = choices.size();
        if (itemCount > choiceCount) {
            return false;
        }
        if (itemCount == 0) {
            return true;
        }
        if (itemCount == 1) {
            ItemStack single = items.get(0);
            for (int c = 0; c < choiceCount; c++) {
                if (choices.get(c).test(single)) {
                    return true;
                }
            }
            return false;
        }
        if (choiceCount <= Integer.SIZE) {
            return matchItemsToChoicesBitmask(items, choices, itemCount, choiceCount);
        }
        return matchItemsToChoicesGeneral(items, choices, itemCount, choiceCount);
    }

    private static boolean matchItemsToChoicesBitmask(
        List<ItemStack> items,
        List<RecipeChoice> choices,
        int itemCount,
        int choiceCount
    ) {
        int[] itemMasks = new int[itemCount];
        int[] assignedItem = new int[choiceCount];
        Arrays.fill(assignedItem, -1);
        int usedChoiceMask = 0;
        int[] visitedMaskRef = null;

        for (int itemIdx = 0; itemIdx < itemCount; itemIdx++) {
            ItemStack item = items.get(itemIdx);
            int mask = 0;
            for (int c = 0; c < choiceCount; c++) {
                if (choices.get(c).test(item)) {
                    mask |= (1 << c);
                }
            }
            if (mask == 0) {
                return false;
            }
            itemMasks[itemIdx] = mask;
            int freeMask = mask & ~usedChoiceMask;
            if (freeMask != 0) {
                int c = Integer.numberOfTrailingZeros(freeMask);
                assignedItem[c] = itemIdx;
                usedChoiceMask |= (1 << c);
            } else {
                if (visitedMaskRef == null) {
                    visitedMaskRef = new int[1];
                } else {
                    visitedMaskRef[0] = 0;
                }
                int claimedChoice = assignChoiceBitmask(itemIdx, itemMasks, assignedItem, visitedMaskRef);
                if (claimedChoice < 0) {
                    return false;
                }
                usedChoiceMask |= (1 << claimedChoice);
            }
        }
        return true;
    }

    private static int assignChoiceBitmask(int item, int[] itemMasks, int[] assignedItem, int[] visitedMaskRef) {
        int candidates = itemMasks[item] & ~visitedMaskRef[0];
        while (candidates != 0) {
            int bit = candidates & -candidates;
            candidates ^= bit;
            if ((visitedMaskRef[0] & bit) != 0) {
                continue;
            }
            visitedMaskRef[0] |= bit;
            int choice = Integer.numberOfTrailingZeros(bit);
            int prevItem = assignedItem[choice];
            if (prevItem < 0) {
                assignedItem[choice] = item;
                return choice;
            }
            int claimed = assignChoiceBitmask(prevItem, itemMasks, assignedItem, visitedMaskRef);
            if (claimed >= 0) {
                assignedItem[choice] = item;
                return claimed;
            }
        }
        return -1;
    }

    private static boolean matchItemsToChoicesGeneral(
        List<ItemStack> items,
        List<RecipeChoice> choices,
        int itemCount,
        int choiceCount
    ) {
        boolean[][] matches = new boolean[itemCount][choiceCount];
        int[] assignedItem = new int[choiceCount];
        Arrays.fill(assignedItem, -1);
        int[] visitedStamp = new int[choiceCount];
        int stamp = 0;

        for (int itemIdx = 0; itemIdx < itemCount; itemIdx++) {
            ItemStack item = items.get(itemIdx);
            boolean anyMatch = false;
            int freeChoice = -1;
            for (int c = 0; c < choiceCount; c++) {
                if (choices.get(c).test(item)) {
                    matches[itemIdx][c] = true;
                    anyMatch = true;
                    if (freeChoice < 0 && assignedItem[c] < 0) {
                        freeChoice = c;
                    }
                }
            }
            if (!anyMatch) {
                return false;
            }
            if (freeChoice >= 0) {
                assignedItem[freeChoice] = itemIdx;
            } else if (!assignChoiceGeneral(itemIdx, matches, assignedItem, visitedStamp, ++stamp)) {
                return false;
            }
        }
        return true;
    }

    private static boolean assignChoiceGeneral(
        int item,
        boolean[][] matches,
        int[] assignedItem,
        int[] visitedStamp,
        int stamp
    ) {
        boolean[] row = matches[item];
        for (int choice = 0; choice < assignedItem.length; choice++) {
            if (visitedStamp[choice] == stamp || !row[choice]) {
                continue;
            }
            visitedStamp[choice] = stamp;
            if (assignedItem[choice] < 0 || assignChoiceGeneral(assignedItem[choice], matches, assignedItem, visitedStamp, stamp)) {
                assignedItem[choice] = item;
                return true;
            }
        }
        return false;
    }
}
