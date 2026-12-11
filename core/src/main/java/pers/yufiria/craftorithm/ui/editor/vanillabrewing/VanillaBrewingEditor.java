package pers.yufiria.craftorithm.ui.editor.vanillabrewing;

import crypticlib.ui.display.Icon;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.menu.editor.VanillaBrewingEditorConfig;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.BrewingRecipe;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.editor.RecipeEditor;

import java.util.List;
import java.util.Map;

/**
 * 酿造台配方编辑器
 */
public final class VanillaBrewingEditor extends RecipeEditor {

    private static final List<String> LAYOUT = List.of(
        "B###O###D",
        "##G##FFF#",
        "####AFRK#",
        "##I##FFF#",
        "#########"
    );
    private static final int INPUT_SLOT = 29;
    private static final int INGREDIENT_SLOT = 11;
    private static final int RESULT_SLOT = 24;

    private final BrewingRecipe brewingRecipe;

    public VanillaBrewingEditor(@NotNull Player player, @NotNull NamespacedKey recipeKey, @NotNull BrewingRecipe recipe) {
        super(player, recipeKey, recipeKey.toString());
        this.brewingRecipe = recipe;
        this.display = new MenuDisplay(
            VanillaBrewingEditorConfig.TITLE.value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(VanillaBrewingEditorConfig.FRAME_ICON),
                'K', () -> getResultSaveAllComponentsIcon(VanillaBrewingEditorConfig.RESULT_SAVE_ALL_COMPONENTS_ICON),
                'O', () -> getAutoDiscoverIcon(VanillaBrewingEditorConfig.AUTO_DISCOVER_ICON),
                'A', this::getConfirmIcon,
                'F', translatableIconCreator(VanillaBrewingEditorConfig.RESULT_FRAME_ICON),
                'B', () -> getBackIcon(VanillaBrewingEditorConfig.BACK_ICON),
                'D', () -> getDeleteIcon(VanillaBrewingEditorConfig.DELETE_ICON)
            ))
        );
    }

    @Override
    protected void fillRecipeData(Inventory inventory) {
        inventory.setItem(INPUT_SLOT, brewingRecipe.input().getItemStack().clone());
        inventory.setItem(INGREDIENT_SLOT, brewingRecipe.ingredient().getItemStack().clone());
        inventory.setItem(RESULT_SLOT, brewingRecipe.getResult().clone());
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(VanillaBrewingEditorConfig.CONFIRM_ICON, event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_INGREDIENTS, INPUT_SLOT, INGREDIENT_SLOT)) return;

            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;
            String inputId = resolveIngredientId(storedItems.get(INPUT_SLOT));
            String ingredientId = resolveIngredientId(storedItems.get(INGREDIENT_SLOT));

            saveEdit((Player) event.getWhoClicked(), configWrapper -> {
                configWrapper.set("type", SimpleRecipeTypes.VANILLA_BREWING.typeKey());
                configWrapper.set("result", resultId.toString());
                if (inputId != null) configWrapper.set("input", inputId);
                if (ingredientId != null) configWrapper.set("ingredient", ingredientId);
            });
        });
    }
}
