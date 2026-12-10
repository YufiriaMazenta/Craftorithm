package pers.yufiria.craftorithm.recipe.ingredient.restriction.impl;

import crypticlib.CrypticLib;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.NamespacedItemId;
import pers.yufiria.craftorithm.recipe.ingredient.CompiledItemIdMatcher;
import pers.yufiria.craftorithm.recipe.ingredient.ItemIdIngredientMatcher;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.IngredientRestrictionRule;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.IngredientRestrictionRuleFactory;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.RecipeKeyMatcher;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.RecipeKeyMatcherSet;

import java.util.Collection;
import java.util.List;

/**
 * 基于物品 ID 的合成限制规则
 * <p>
 * 匹配指定物品 ID 的物品，阻止其参与指定配方
 */
public final class ItemIdRestrictionRule implements IngredientRestrictionRule, ItemIdIngredientMatcher {

    public static final IngredientRestrictionRuleFactory FACTORY = new IngredientRestrictionRuleFactory() {
        @Override
        public @NotNull String type() {
            return "item_id";
        }

        @Override
        public @NotNull IngredientRestrictionRule load(@NotNull ConfigurationSection section) {
            String itemId = section.getString("item_id", "");
            List<String> recipes = section.getStringList("recipes");
            return new ItemIdRestrictionRule(itemId, RecipeKeyMatcher.ofList(recipes));
        }
    };

    private final CompiledItemIdMatcher matcher;
    private final List<RecipeKeyMatcher> recipeMatchers;
    private final RecipeKeyMatcherSet recipeMatcherSet;

    public ItemIdRestrictionRule(String itemId, List<RecipeKeyMatcher> recipeMatchers) {
        NamespacedItemId namespacedItemId = NamespacedItemId.fromString(itemId);
        if (namespacedItemId == null) {
            //配置里的物品id无法解析时不能让整次配置重载失败, 记录一条警告并让该条规则永不命中
            CrypticLib.warn("Unknown item id '" + itemId + "' in config.yml ingredient_restriction_rules, this rule will be ignored");
            this.matcher = CompiledItemIdMatcher.EMPTY;
        } else {
            this.matcher = CompiledItemIdMatcher.ofSingle(namespacedItemId);
        }
        this.recipeMatchers = recipeMatchers;
        this.recipeMatcherSet = RecipeKeyMatcherSet.of(recipeMatchers);
    }

    @Override
    public boolean isBlocked(@NotNull ItemStack item, @Nullable NamespacedKey recipeKey) {
        if (matcher.isEmpty()) {
            return false;
        }
        // 先做 O(1) 配方 Key 判定，不命中时完全跳过物品源匹配
        if (!recipeMatcherSet.matches(recipeKey)) {
            return false;
        }
        return matcher.matches(item);
    }

    @Override
    public boolean matches(@NotNull ItemStack item) {
        return matcher.matches(item);
    }

    @Override
    public Collection<NamespacedItemId> itemIds() {
        return matcher.itemIds();
    }

    public List<RecipeKeyMatcher> recipeMatchers() {
        return recipeMatchers;
    }

}
