package pers.yufiria.craftorithm.ui.editor.vanillastonecutting;

import crypticlib.ui.display.Icon;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.StonecuttingRecipe;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.menu.editor.VanillaStonecuttingEditorConfig;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.editor.RecipeEditor;

import java.util.List;
import java.util.Map;

/**
 * 切石机配方编辑器
 */
public final class VanillaStonecuttingEditor extends RecipeEditor {

    private static final List<String> LAYOUT = List.of(
        "B###O###D",
        "#####FFF#",
        "##I#AFRK#",
        "#####FFF#",
        "#########",
        "#########"
    );
    private static final int INGREDIENT_SLOT = 20;
    private static final int RESULT_SLOT = 24;

    private final StonecuttingRecipe stonecuttingRecipe;

    public VanillaStonecuttingEditor(@NotNull Player player, @NotNull NamespacedKey recipeKey, @NotNull StonecuttingRecipe recipe) {
        super(player, recipeKey, recipeKey.toString());
        this.stonecuttingRecipe = recipe;
        this.display = new MenuDisplay(
            VanillaStonecuttingEditorConfig.TITLE.value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(VanillaStonecuttingEditorConfig.FRAME_ICON),
                'K', () -> getResultSaveAllComponentsIcon(VanillaStonecuttingEditorConfig.RESULT_SAVE_ALL_COMPONENTS_ICON),
                'O', () -> getAutoDiscoverIcon(VanillaStonecuttingEditorConfig.AUTO_DISCOVER_ICON),
                'F', translatableIconCreator(VanillaStonecuttingEditorConfig.RESULT_FRAME_ICON),
                'A', this::getConfirmIcon,
                'B', () -> getBackIcon(VanillaStonecuttingEditorConfig.BACK_ICON),
                'D', () -> getDeleteIcon(VanillaStonecuttingEditorConfig.DELETE_ICON)
            ))
        );
    }

    @Override
    protected void fillRecipeData(Inventory inventory) {
        inventory.setItem(INGREDIENT_SLOT, stonecuttingRecipe.getInput().clone());
        inventory.setItem(RESULT_SLOT, stonecuttingRecipe.getResult().clone());
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(VanillaStonecuttingEditorConfig.CONFIRM_ICON, event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;

            String ingredientId = resolveIngredientId(storedItems.get(INGREDIENT_SLOT));
            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;

            saveEdit((Player) event.getWhoClicked(), configWrapper -> {
                configWrapper.set("type", SimpleRecipeTypes.VANILLA_STONECUTTING.typeKey());
                if (ingredientId != null) configWrapper.set("ingredient", ingredientId);
                configWrapper.set("result", resultId.toString());
            });
        });
    }
}
