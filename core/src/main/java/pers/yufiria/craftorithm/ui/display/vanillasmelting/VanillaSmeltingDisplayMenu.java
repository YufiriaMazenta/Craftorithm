package pers.yufiria.craftorithm.ui.display.vanillasmelting;

import crypticlib.ui.display.Icon;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.menu.display.VanillaSmeltingBlastDisplayConfig;
import pers.yufiria.craftorithm.config.menu.display.VanillaSmeltingCampfireDisplayConfig;
import pers.yufiria.craftorithm.config.menu.display.VanillaSmeltingFurnaceDisplayConfig;
import pers.yufiria.craftorithm.config.menu.display.VanillaSmeltingSmokerDisplayConfig;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayMenu;
import pers.yufiria.craftorithm.ui.icon.ActionIcon;
import pers.yufiria.craftorithm.ui.icon.IconParser;
import pers.yufiria.craftorithm.ui.icon.ItemDisplayIcon;

import java.util.Map;

public class VanillaSmeltingDisplayMenu extends RecipeDisplayMenu<CookingRecipe<?>> {

    private final String rewardExpStr;
    private final String cookingTimeStr;
    private final Map<String, String> textReplaceMap;

    public VanillaSmeltingDisplayMenu(@NotNull Player player, CookingRecipe<?> recipe) {
        super(player, recipe);
        this.rewardExpStr = String.valueOf(recipe.getExperience());
        this.cookingTimeStr = String.valueOf(recipe.getCookingTime());
        this.textReplaceMap = Map.of("<reward_exp>", rewardExpStr, "<time>", cookingTimeStr);
        switch (recipe) {
            case FurnaceRecipe ignored -> setDisplay(loadCachedMenuDisplay(
                VanillaSmeltingFurnaceDisplayConfig.class,
                VanillaSmeltingFurnaceDisplayConfig.TITLE,
                VanillaSmeltingFurnaceDisplayConfig.LAYOUT,
                VanillaSmeltingFurnaceDisplayConfig.ICONS
            ));
            case BlastingRecipe ignored -> setDisplay(loadCachedMenuDisplay(
                VanillaSmeltingBlastDisplayConfig.class,
                VanillaSmeltingBlastDisplayConfig.TITLE,
                VanillaSmeltingBlastDisplayConfig.LAYOUT,
                VanillaSmeltingBlastDisplayConfig.ICONS
            ));
            case SmokingRecipe ignored -> setDisplay(loadCachedMenuDisplay(
                VanillaSmeltingSmokerDisplayConfig.class,
                VanillaSmeltingSmokerDisplayConfig.TITLE,
                VanillaSmeltingSmokerDisplayConfig.LAYOUT,
                VanillaSmeltingSmokerDisplayConfig.ICONS
            ));
            case CampfireRecipe ignored -> setDisplay(loadCachedMenuDisplay(
                VanillaSmeltingCampfireDisplayConfig.class,
                VanillaSmeltingCampfireDisplayConfig.TITLE,
                VanillaSmeltingCampfireDisplayConfig.LAYOUT,
                VanillaSmeltingCampfireDisplayConfig.ICONS
            ));
            default -> throw new IllegalStateException("Unexpected value: " + recipe);
        }
    }

    @Override
    public String parsedMenuTitle() {
        return replaceExpAndTime(super.parsedMenuTitle());
    }

    @Override
    public void preprocessIconWhenUpdateLayout(Integer slot, @NotNull Icon icon) {
        if (icon instanceof ActionIcon actionIcon) {
            actionIcon.setTextReplaceMap(textReplaceMap);
        }
        super.preprocessIconWhenUpdateLayout(slot, icon);
    }

    @Override
    protected void applyCustomIconType(@NotNull String iconType, @NotNull ItemDisplayIcon itemDisplayIcon) {
        if (VanillaSmeltingDisplayIconParser.ICON_TYPE_INGREDIENT.equals(iconType)) {
            itemDisplayIcon.setDisplayItem(recipe.getInputChoice().getItemStack());
        }
    }

    protected String replaceExpAndTime(String origin) {
        return origin.replace("<reward_exp>", rewardExpStr).replace("<time>", cookingTimeStr);
    }

    @Override
    public IconParser iconParser() {
        return VanillaSmeltingDisplayIconParser.INSTANCE;
    }
}
