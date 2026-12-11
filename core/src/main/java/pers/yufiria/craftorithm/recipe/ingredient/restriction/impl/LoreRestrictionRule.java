package pers.yufiria.craftorithm.recipe.ingredient.restriction.impl;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.IngredientRestrictionRule;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.IngredientRestrictionRuleFactory;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.RecipeKeyMatcher;

import java.util.List;

/**
 * 基于 Lore 的合成限制规则
 * <p>
 * 匹配物品 Lore 中包含指定文本（去除颜色代码后）的物品，阻止其参与指定配方
 */
public final class LoreRestrictionRule implements IngredientRestrictionRule {

    public static final IngredientRestrictionRuleFactory FACTORY = new IngredientRestrictionRuleFactory() {
        @Override
        public @NotNull String type() {
            return "lore";
        }

        @Override
        public @NotNull IngredientRestrictionRule load(@NotNull ConfigurationSection section) {
            String lore = section.getString("lore", "");
            List<String> recipes = section.getStringList("recipes");
            return new LoreRestrictionRule(lore, RecipeKeyMatcher.ofList(recipes));
        }
    };

    private final String lore;
    private final List<RecipeKeyMatcher> matchers;

    public LoreRestrictionRule(String lore, List<RecipeKeyMatcher> matchers) {
        this.lore = lore;
        this.matchers = matchers;
    }

    @Override
    public boolean isBlocked(@NotNull ItemStack item, @Nullable NamespacedKey recipeKey) {
        //先判配方key, 不命中时不必读取物品meta
        if (!RecipeKeyMatcher.matchesRecipeKey(matchers, recipeKey)) {
            return false;
        }
        if (!item.hasItemMeta()) {
            return false;
        }
        ItemMeta itemMeta = item.getItemMeta();
        if (!itemMeta.hasLore()) {
            return false;
        }
        List<String> itemLore = itemMeta.getLore();
        if (itemLore == null) {
            return false;
        }
        for (String loreLine : itemLore) {
            if (this.lore.equals(ChatColor.stripColor(loreLine))) {
                return true;
            }
        }
        return false;
    }

    public String lore() {
        return lore;
    }

    public List<RecipeKeyMatcher> matchers() {
        return matchers;
    }
}
