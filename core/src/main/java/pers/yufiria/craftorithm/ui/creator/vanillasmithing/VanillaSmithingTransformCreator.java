package pers.yufiria.craftorithm.ui.creator.vanillasmithing;

import crypticlib.ui.display.Icon;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.menu.creator.VanillaSmithingTransformCreatorConfig;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.creator.RecipeCreator;

import java.util.List;
import java.util.Map;

public class VanillaSmithingTransformCreator extends RecipeCreator {

    private static final List<String> LAYOUT = List.of(
        "####O####",
        "######FFF",
        "#T#BCAFRK",
        "######FFF",
        "#########"
    );
    private static final int TEMPLATE_SLOT = 19;
    private static final int BASE_SLOT = 21;
    private static final int ADDITION_SLOT = 23;
    private static final int RESULT_SLOT = 25;

    public VanillaSmithingTransformCreator(@NotNull Player player, @Nullable String recipeId, @Nullable String recipeFileName) {
        super(player, recipeId, recipeFileName);
        this.display = new MenuDisplay(
            VanillaSmithingTransformCreatorConfig.TITLE.value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(VanillaSmithingTransformCreatorConfig.FRAME_ICON),
                'K', () -> getResultSaveAllComponentsIcon(VanillaSmithingTransformCreatorConfig.RESULT_SAVE_ALL_COMPONENTS_ICON),
                'O', () -> getAutoDiscoverIcon(VanillaSmithingTransformCreatorConfig.AUTO_DISCOVER_ICON),
                'C', this::getConfirmIcon,
                'F', translatableIconCreator(VanillaSmithingTransformCreatorConfig.RESULT_FRAME_ICON)
            ))
        );
    }

    @Override
    protected RecipeType recipeType() {
        return SimpleRecipeTypes.VANILLA_SMITHING_TRANSFORM;
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(VanillaSmithingTransformCreatorConfig.CONFIRM_ICON, event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_INGREDIENTS, TEMPLATE_SLOT, BASE_SLOT, ADDITION_SLOT)) return;
            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;
            String templateId = resolveValidatedIngredient(event.getWhoClicked(), storedItems, TEMPLATE_SLOT);
            if (templateId == null) return;
            String baseId = resolveValidatedIngredient(event.getWhoClicked(), storedItems, BASE_SLOT);
            if (baseId == null) return;
            String additionId = resolveValidatedIngredient(event.getWhoClicked(), storedItems, ADDITION_SLOT);
            if (additionId == null) return;

            saveAndRegister((Player) event.getWhoClicked(), resultId, recipeConfig -> {
                recipeConfig.set("template", templateId);
                recipeConfig.set("base", baseId);
                recipeConfig.set("addition", additionId);
            });
        });
    }

}
