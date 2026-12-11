package pers.yufiria.craftorithm.ui.creator.vanillabrewing;

import crypticlib.ui.display.Icon;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.menu.creator.VanillaBrewingCreatorConfig;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.creator.RecipeCreator;

import java.util.List;
import java.util.Map;

public class VanillaBrewingCreator extends RecipeCreator {

    private static final List<String> LAYOUT = List.of(
        "####O####",
        "##G##FFF#",
        "####AFRK#",
        "##I##FFF#",
        "#########"
    );
    private static final int INPUT_SLOT = 29;
    private static final int INGREDIENT_SLOT = 11;
    private static final int RESULT_SLOT = 24;

    public VanillaBrewingCreator(@NotNull Player player, @Nullable String recipeId, @Nullable String recipeFileName) {
        super(player, recipeId, recipeFileName);
        this.display = new MenuDisplay(
            VanillaBrewingCreatorConfig.TITLE.value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(VanillaBrewingCreatorConfig.FRAME_ICON),
                'K', () -> getResultSaveAllComponentsIcon(VanillaBrewingCreatorConfig.RESULT_SAVE_ALL_COMPONENTS_ICON),
                'O', () -> getAutoDiscoverIcon(VanillaBrewingCreatorConfig.AUTO_DISCOVER_ICON),
                'A', this::getConfirmIcon,
                'F', translatableIconCreator(VanillaBrewingCreatorConfig.RESULT_FRAME_ICON)
            ))
        );
    }

    @Override
    protected RecipeType recipeType() {
        return SimpleRecipeTypes.VANILLA_BREWING;
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(VanillaBrewingCreatorConfig.CONFIRM_ICON, event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_INGREDIENTS, INPUT_SLOT, INGREDIENT_SLOT)) return;
            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;
            String inputId = resolveValidatedIngredient(event.getWhoClicked(), storedItems, INPUT_SLOT);
            if (inputId == null) return;
            String ingredientId = resolveValidatedIngredient(event.getWhoClicked(), storedItems, INGREDIENT_SLOT);
            if (ingredientId == null) return;

            saveAndRegister((Player) event.getWhoClicked(), resultId, recipeConfig -> {
                recipeConfig.set("input", inputId);
                recipeConfig.set("ingredient", ingredientId);
            });
        });
    }

}
