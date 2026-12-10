package pers.yufiria.craftorithm.ui.display.vanillastonecutting;

import org.bukkit.entity.Player;
import org.bukkit.inventory.StonecuttingRecipe;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.menu.display.VanillaStonecuttingDisplayConfig;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayMenu;
import pers.yufiria.craftorithm.ui.icon.IconParser;
import pers.yufiria.craftorithm.ui.icon.ItemDisplayIcon;

public class VanillaStonecuttingDisplayMenu extends RecipeDisplayMenu<StonecuttingRecipe> {

    public VanillaStonecuttingDisplayMenu(@NotNull Player player, StonecuttingRecipe recipe) {
        super(player, recipe);
        setDisplay(loadCachedMenuDisplay(
            VanillaStonecuttingDisplayConfig.class,
            VanillaStonecuttingDisplayConfig.TITLE,
            VanillaStonecuttingDisplayConfig.LAYOUT,
            VanillaStonecuttingDisplayConfig.ICONS
        ));
    }

    @Override
    protected void applyCustomIconType(@NotNull String iconType, @NotNull ItemDisplayIcon itemDisplayIcon) {
        if (VanillaStonecuttingDisplayIconParser.ICON_TYPE_INGREDIENT.equals(iconType)) {
            itemDisplayIcon.setDisplayItem(recipe.getInputChoice().getItemStack());
        }
    }

    @Override
    public IconParser iconParser() {
        return VanillaStonecuttingDisplayIconParser.INSTANCE;
    }

}
