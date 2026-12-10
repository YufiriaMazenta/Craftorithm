package pers.yufiria.craftorithm.recipe.ingredient.restriction.impl;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.IngredientRestrictionRule;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.IngredientRestrictionRuleFactory;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.RecipeKeyMatcher;
import pers.yufiria.craftorithm.recipe.ingredient.restriction.RecipeKeyMatcherSet;

import java.util.List;

/**
 * 基于 Lore 的合成限制规则
 * <p>
 * 匹配物品 Lore 中包含指定文本（去除颜色代码后）的物品，阻止其参与指定配方
 */
public final class LoreRestrictionRule implements IngredientRestrictionRule {

    private static final char COLOR_CHAR = '\u00A7';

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
    private final RecipeKeyMatcherSet recipeMatcherSet;

    public LoreRestrictionRule(String lore, List<RecipeKeyMatcher> matchers) {
        this.lore = lore;
        this.matchers = matchers;
        this.recipeMatcherSet = RecipeKeyMatcherSet.of(matchers);
    }

    @Override
    public boolean isBlocked(@NotNull ItemStack item, @Nullable NamespacedKey recipeKey) {
        if (!item.hasItemMeta()) {
            return false;
        }
        // 先做 O(1) 配方 Key 判定，不命中时完全避免 getItemMeta() 深拷贝与 Lore 反序列化
        if (!recipeMatcherSet.matches(recipeKey)) {
            return false;
        }
        ItemMeta itemMeta = item.getItemMeta();
        if (itemMeta == null || !itemMeta.hasLore()) {
            return false;
        }
        List<String> itemLore = itemMeta.getLore();
        if (itemLore == null) {
            return false;
        }
        for (int i = 0, size = itemLore.size(); i < size; i++) {
            if (equalsStrippedColor(itemLore.get(i), this.lore)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 零分配比较：跳过 {@code §[0-9A-FK-ORX]} 颜色码（含旧版 RGB 十六进制 {@code §x§r§r§g§g§b§b}），
     * 与 {@code net.md_5.bungee.api.ChatColor.stripColor(raw).equals(expected)} 语义完全等价。
     */
    static boolean equalsStrippedColor(@Nullable String raw, @NotNull String expected) {
        if (raw == null) {
            return false;
        }
        int firstColor = raw.indexOf(COLOR_CHAR);
        if (firstColor == -1) {
            return expected.equals(raw);
        }
        int rawLen = raw.length();
        int expLen = expected.length();
        int i = 0;
        int j = 0;
        while (i < rawLen) {
            char c = raw.charAt(i);
            if (c == COLOR_CHAR && i + 1 < rawLen && isColorCodeChar(raw.charAt(i + 1))) {
                i += 2;
                continue;
            }
            if (j >= expLen || c != expected.charAt(j)) {
                return false;
            }
            i++;
            j++;
        }
        return j == expLen;
    }

    private static boolean isColorCodeChar(char c) {
        return (c >= '0' && c <= '9')
            || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')
            || (c >= 'k' && c <= 'o') || (c >= 'K' && c <= 'O')
            || c == 'r' || c == 'R'
            || c == 'x' || c == 'X';
    }

    public String lore() {
        return lore;
    }

    public List<RecipeKeyMatcher> matchers() {
        return matchers;
    }

}
