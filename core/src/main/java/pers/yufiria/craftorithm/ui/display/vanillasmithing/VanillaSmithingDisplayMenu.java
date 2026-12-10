package pers.yufiria.craftorithm.ui.display.vanillasmithing;

import crypticlib.MinecraftVersion;
import org.bukkit.entity.Player;
import org.bukkit.inventory.SmithingRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.SmithingTrimRecipe;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.menu.display.VanillaSmithingTransformDisplayConfig;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayMenu;
import pers.yufiria.craftorithm.ui.icon.IconParser;
import pers.yufiria.craftorithm.ui.icon.ItemDisplayIcon;

public class VanillaSmithingDisplayMenu extends RecipeDisplayMenu<SmithingRecipe> {

    private static final boolean SUPPORTS_TEMPLATE = !MinecraftVersion.current().before(MinecraftVersion.V1_20);

    public VanillaSmithingDisplayMenu(@NotNull Player player, SmithingRecipe recipe) {
        super(player, recipe);
        setDisplay(loadCachedMenuDisplay(
            VanillaSmithingTransformDisplayConfig.class,
            VanillaSmithingTransformDisplayConfig.TITLE,
            VanillaSmithingTransformDisplayConfig.LAYOUT,
            VanillaSmithingTransformDisplayConfig.ICONS
        ));
    }

    @Override
    protected void applyCustomIconType(@NotNull String iconType, @NotNull ItemDisplayIcon itemDisplayIcon) {
        switch (iconType) {
            case VanillaSmithingDisplayIconParser.ICON_TYPE_TEMPLATE -> showTemplate(itemDisplayIcon);
            case VanillaSmithingDisplayIconParser.ICON_TYPE_BASE ->
                itemDisplayIcon.setDisplayItem(recipe.getBase().getItemStack());
            case VanillaSmithingDisplayIconParser.ICON_TYPE_ADDITION ->
                itemDisplayIcon.setDisplayItem(recipe.getAddition().getItemStack());
        }
    }

    /**
     * 显示锻造模板, 1.20以下不支持模板, 显示为空
     */
    private void showTemplate(ItemDisplayIcon itemDisplayIcon) {
        if (!SUPPORTS_TEMPLATE) {
            itemDisplayIcon.setDisplayItem(null);
            return;
        }
        if (recipe instanceof SmithingTransformRecipe transformRecipe) {
            itemDisplayIcon.setDisplayItem(transformRecipe.getTemplate().getItemStack());
        } else if (recipe instanceof SmithingTrimRecipe trimRecipe) {
            itemDisplayIcon.setDisplayItem(trimRecipe.getTemplate().getItemStack());
        } else {
            itemDisplayIcon.setDisplayItem(null);
        }
    }

    @Override
    public IconParser iconParser() {
        return VanillaSmithingDisplayIconParser.INSTANCE;
    }
}
