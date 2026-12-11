package pers.yufiria.craftorithm.ui.editor.anvil;

import crypticlib.CrypticLib;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.menu.editor.AnvilEditorConfig;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.recipe.anvil.AnvilRecipe;
import pers.yufiria.craftorithm.ui.StackedIngredientIdResolver;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.editor.RecipeEditor;
import pers.yufiria.craftorithm.ui.icon.NumberInputIcon;

import java.util.List;
import java.util.Map;

/**
 * 铁砧配方编辑器
 */
public final class AnvilEditor extends RecipeEditor {

    private static final List<String> LAYOUT = List.of(
        "X###O###D",
        "#B#A###RK",
        "##L###C##",
        "#########"
    );
    private static final int BASE_SLOT = 10;
    private static final int ADDITION_SLOT = 12;
    private static final int RESULT_SLOT = 16;

    private final AnvilRecipe anvilRecipe;
    private int costLevel;

    public AnvilEditor(@NotNull Player player, @NotNull NamespacedKey recipeKey, @NotNull AnvilRecipe recipe) {
        super(player, recipeKey, recipeKey.toString());
        this.anvilRecipe = recipe;
        this.costLevel = recipe.costLevel();
        this.display = new MenuDisplay(
            AnvilEditorConfig.TITLE.value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(AnvilEditorConfig.FRAME_ICON),
                'K', () -> getResultSaveAllComponentsIcon(AnvilEditorConfig.RESULT_SAVE_ALL_COMPONENTS_ICON),
                'O', () -> getAutoDiscoverIcon(AnvilEditorConfig.AUTO_DISCOVER_ICON),
                'C', this::getConfirmIcon,
                'L', this::getCostLevelIcon,
                'X', () -> getBackIcon(AnvilEditorConfig.BACK_ICON),
                'D', () -> getDeleteIcon(AnvilEditorConfig.DELETE_ICON)
            ))
        );
    }

    @Override
    protected void fillRecipeData(Inventory inventory) {
        inventory.setItem(BASE_SLOT, anvilRecipe.base().getItemStack().clone());
        inventory.setItem(ADDITION_SLOT, anvilRecipe.addition().getItemStack().clone());

        ItemStack resultItem = ItemManager.INSTANCE.matchItem(anvilRecipe.result()).orElse(null);
        if (resultItem == null) {
            CrypticLib.warn("Anvil recipe result not found: " + anvilRecipe.result() + ", editor result slot left empty");
            return;
        }
        inventory.setItem(RESULT_SLOT, resultItem.clone());
    }

    private Icon getCostLevelIcon() {
        return NumberInputIcon.fromConfig(
            AnvilEditorConfig.COST_LEVEL_ICON,
            this,
            "<level>",
            () -> String.valueOf(costLevel),
            Languages.COMMAND_CREATE_INPUT_HINT_ANVIL_COST_LEVEL,
            input -> costLevel = Math.max(0, input.intValue())
        );
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(AnvilEditorConfig.CONFIRM_ICON, event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;

            String baseId = resolveIngredientId(storedItems.get(BASE_SLOT));
            String additionId = resolveIngredientId(storedItems.get(ADDITION_SLOT));
            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;

            saveEdit((Player) event.getWhoClicked(), configWrapper -> {
                configWrapper.set("type", SimpleRecipeTypes.ANVIL.typeKey());
                configWrapper.set("result", resultId.toString());
                if (baseId != null) configWrapper.set("base", baseId);
                if (additionId != null) configWrapper.set("addition", additionId);
                configWrapper.set("cost_level", costLevel);
            });
        });
    }

    @Override
    public @Nullable String resolveIngredientId(@Nullable ItemStack item) {
        return StackedIngredientIdResolver.INSTANCE.resolveIngredientId(item);
    }

}
