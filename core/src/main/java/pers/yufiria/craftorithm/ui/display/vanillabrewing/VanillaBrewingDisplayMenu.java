package pers.yufiria.craftorithm.ui.display.vanillabrewing;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.menu.display.VanillaBrewingDisplayConfig;
import pers.yufiria.craftorithm.recipe.BrewingRecipe;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayMenu;
import pers.yufiria.craftorithm.ui.icon.IconParser;
import pers.yufiria.craftorithm.ui.icon.ItemDisplayIcon;

public class VanillaBrewingDisplayMenu extends RecipeDisplayMenu<BrewingRecipe> {

    public VanillaBrewingDisplayMenu(@NotNull Player player, BrewingRecipe recipe) {
        super(player, recipe);
        setDisplay(loadCachedMenuDisplay(
            VanillaBrewingDisplayConfig.class,
            VanillaBrewingDisplayConfig.TITLE,
            VanillaBrewingDisplayConfig.LAYOUT,
            VanillaBrewingDisplayConfig.ICONS
        ));
    }

    @Override
    protected void applyCustomIconType(@NotNull String iconType, @NotNull ItemDisplayIcon itemDisplayIcon) {
        switch (iconType) {
            case VanillaBrewingDisplayIconParser.ICON_TYPE_INGREDIENT ->
                itemDisplayIcon.setDisplayItem(recipe.ingredient().getItemStack());
            case VanillaBrewingDisplayIconParser.ICON_TYPE_INPUT ->
                itemDisplayIcon.setDisplayItem(recipe.input().getItemStack());
        }
    }

    @Override
    public IconParser iconParser() {
        return VanillaBrewingDisplayIconParser.INSTANCE;
    }

}
