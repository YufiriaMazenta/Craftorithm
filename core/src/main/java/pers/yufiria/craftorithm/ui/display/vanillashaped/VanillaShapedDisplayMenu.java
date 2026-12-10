package pers.yufiria.craftorithm.ui.display.vanillashaped;

import org.bukkit.entity.Player;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.menu.display.VanillaShapedDisplayConfig;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayMenu;
import pers.yufiria.craftorithm.ui.icon.IconParser;
import pers.yufiria.craftorithm.ui.icon.ItemDisplayIcon;

import java.util.Map;
import java.util.Optional;

public class VanillaShapedDisplayMenu extends RecipeDisplayMenu<ShapedRecipe> {

    // 缓存 shape 与 choiceMap, 避免每个网格槽位都触发 ShapedRecipe.getChoiceMap() 的整表深拷贝
    private final String[] shape;
    private final Map<Character, RecipeChoice> choiceMap;

    public VanillaShapedDisplayMenu(@NotNull Player player, ShapedRecipe shapedRecipe) {
        super(player, shapedRecipe);
        this.shape = shapedRecipe.getShape();
        this.choiceMap = shapedRecipe.getChoiceMap();
        setDisplay(loadCachedMenuDisplay(
            VanillaShapedDisplayConfig.class,
            VanillaShapedDisplayConfig.TITLE,
            VanillaShapedDisplayConfig.LAYOUT,
            VanillaShapedDisplayConfig.ICONS
        ));
    }

    @Override
    protected void applyCustomIconType(@NotNull String iconType, @NotNull ItemDisplayIcon itemDisplayIcon) {
        if (VanillaShapedDisplayIconParser.ICON_TYPE_INGREDIENT.equals(iconType)) {
            showIngredient(itemDisplayIcon);
        }
    }

    /**
     * 在3x3网格槽位上显示对应的材料
     */
    private void showIngredient(ItemDisplayIcon itemDisplayIcon) {
        Optional<Object> slotOpt = itemDisplayIcon.getData("ingredient_slot");
        if (slotOpt.isEmpty()) return;
        int ingredientSlot = (int) slotOpt.get();
        int row = ingredientSlot / 3;
        int column = ingredientSlot % 3;
        if (row >= shape.length) return;
        String line = shape[row];
        if (column >= line.length()) return;
        char c = line.charAt(column);
        RecipeChoice recipeChoice = choiceMap.get(c);
        if (recipeChoice == null) return;
        itemDisplayIcon.setDisplayItem(recipeChoice.getItemStack());
    }

    @Override
    public IconParser iconParser() {
        return VanillaShapedDisplayIconParser.INSTANCE;
    }

}
