package pers.yufiria.craftorithm.ui.display.vanillashapeless;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.menu.display.VanillaShapelessDisplayConfig;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayMenu;
import pers.yufiria.craftorithm.ui.icon.IconParser;
import pers.yufiria.craftorithm.ui.icon.ItemDisplayIcon;

import java.util.List;
import java.util.Optional;

public class VanillaShapelessDisplayMenu extends RecipeDisplayMenu<ShapelessRecipe> {

    private final List<RecipeChoice> choiceList;

    public VanillaShapelessDisplayMenu(@NotNull Player player, ShapelessRecipe recipe) {
        super(player, recipe);
        this.choiceList = recipe.getChoiceList();
        setDisplay(loadCachedMenuDisplay(
            VanillaShapelessDisplayConfig.class,
            VanillaShapelessDisplayConfig.TITLE,
            VanillaShapelessDisplayConfig.LAYOUT,
            VanillaShapelessDisplayConfig.ICONS
        ));
    }

    @Override
    protected void applyCustomIconType(@NotNull String iconType, @NotNull ItemDisplayIcon itemDisplayIcon) {
        if (VanillaShapelessDisplayIconParser.ICON_TYPE_INGREDIENT.equals(iconType)) {
            showIngredient(itemDisplayIcon);
        }
    }

    /**
     * 按材料序号显示对应的材料, 序号越界时不做处理
     */
    private void showIngredient(ItemDisplayIcon itemDisplayIcon) {
        Optional<Object> slotOpt = itemDisplayIcon.getData("ingredient_slot");
        if (slotOpt.isEmpty()) return;
        int ingredientSlot = (int) slotOpt.get();
        if (ingredientSlot >= choiceList.size()) return;
        RecipeChoice recipeChoice = choiceList.get(ingredientSlot);
        if (recipeChoice != null) {
            itemDisplayIcon.setDisplayItem(recipeChoice.getItemStack());
        } else {
            itemDisplayIcon.setDisplayItem(new ItemStack(Material.AIR));
        }
    }

    @Override
    public IconParser iconParser() {
        return VanillaShapelessDisplayIconParser.INSTANCE;
    }
}
