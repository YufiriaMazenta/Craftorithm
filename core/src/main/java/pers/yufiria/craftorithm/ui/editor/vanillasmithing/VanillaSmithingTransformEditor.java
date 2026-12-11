package pers.yufiria.craftorithm.ui.editor.vanillasmithing;

import crypticlib.ui.display.Icon;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmithingRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.menu.editor.VanillaSmithingTransformEditorConfig;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.editor.RecipeEditor;

import java.util.List;
import java.util.Map;

/**
 * 锻造台配方编辑器
 */
public final class VanillaSmithingTransformEditor extends RecipeEditor {

    private static final List<String> LAYOUT = List.of(
        "X###O###D",
        "######FFF",
        "#T#BCAFRK",
        "######FFF",
        "#########"
    );
    private static final int TEMPLATE_SLOT = 19;
    private static final int BASE_SLOT = 21;
    private static final int ADDITION_SLOT = 23;
    private static final int RESULT_SLOT = 25;

    private final SmithingRecipe smithingRecipe;

    public VanillaSmithingTransformEditor(@NotNull Player player, @NotNull NamespacedKey recipeKey, @NotNull SmithingRecipe recipe) {
        super(player, recipeKey, recipeKey.toString());
        this.smithingRecipe = recipe;
        this.display = new MenuDisplay(
            VanillaSmithingTransformEditorConfig.TITLE.value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(VanillaSmithingTransformEditorConfig.FRAME_ICON),
                'K', () -> getResultSaveAllComponentsIcon(VanillaSmithingTransformEditorConfig.RESULT_SAVE_ALL_COMPONENTS_ICON),
                'O', () -> getAutoDiscoverIcon(VanillaSmithingTransformEditorConfig.AUTO_DISCOVER_ICON),
                'F', translatableIconCreator(VanillaSmithingTransformEditorConfig.RESULT_FRAME_ICON),
                'C', this::getConfirmIcon,
                'X', () -> getBackIcon(VanillaSmithingTransformEditorConfig.BACK_ICON),
                'D', () -> getDeleteIcon(VanillaSmithingTransformEditorConfig.DELETE_ICON)
            ))
        );
    }

    @Override
    protected void fillRecipeData(Inventory inventory) {
        inventory.setItem(BASE_SLOT, smithingRecipe.getBase().getItemStack().clone());
        inventory.setItem(ADDITION_SLOT, smithingRecipe.getAddition().getItemStack().clone());
        inventory.setItem(TEMPLATE_SLOT, ((SmithingTransformRecipe) smithingRecipe).getTemplate().getItemStack().clone());
        inventory.setItem(RESULT_SLOT, smithingRecipe.getResult().clone());
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(VanillaSmithingTransformEditorConfig.CONFIRM_ICON, event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;

            String baseId = resolveIngredientId(storedItems.get(BASE_SLOT));
            String additionId = resolveIngredientId(storedItems.get(ADDITION_SLOT));
            String templateId = resolveIngredientId(storedItems.get(TEMPLATE_SLOT));
            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;

            saveEdit((Player) event.getWhoClicked(), configWrapper -> {
                configWrapper.set("type", SimpleRecipeTypes.VANILLA_SMITHING_TRANSFORM.typeKey());
                if (baseId != null) configWrapper.set("base", baseId);
                if (additionId != null) configWrapper.set("addition", additionId);
                if (templateId != null) configWrapper.set("template", templateId);
                configWrapper.set("result", resultId.toString());
            });
        });
    }
}
