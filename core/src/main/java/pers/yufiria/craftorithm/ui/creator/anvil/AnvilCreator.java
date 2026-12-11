package pers.yufiria.craftorithm.ui.creator.anvil;

import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconCreator;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.menu.creator.AnvilCreatorConfig;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.ui.StackedIngredientIdResolver;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.creator.RecipeCreator;
import pers.yufiria.craftorithm.ui.icon.NumberInputIcon;

import java.util.List;
import java.util.Map;

public class AnvilCreator extends RecipeCreator {

    private static final List<String> LAYOUT = List.of(
        "####O####",
        "##B#A#RK#",
        "#########",
        "####C####",
        "####L####"
    );
    private static final int BASE_SLOT = 11;
    private static final int ADDITION_SLOT = 13;
    private static final int RESULT_SLOT = 15;

    private int costLevel;

    public AnvilCreator(@NotNull Player player, @Nullable String recipeId, @Nullable String recipeFileName) {
        super(player, recipeId, recipeFileName);
        this.costLevel = AnvilCreatorConfig.DEFAULT_COST_LEVEL.value();
        this.display = new MenuDisplay(
            AnvilCreatorConfig.TITLE.value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(AnvilCreatorConfig.FRAME_ICON),
                'K', () -> getResultSaveAllComponentsIcon(AnvilCreatorConfig.RESULT_SAVE_ALL_COMPONENTS_ICON),
                'O', () -> getAutoDiscoverIcon(AnvilCreatorConfig.AUTO_DISCOVER_ICON),
                'C', this::getConfirmIcon,
                'L', this::getCostLevelIcon
            ))
        );
    }

    @Override
    protected RecipeType recipeType() {
        return SimpleRecipeTypes.ANVIL;
    }

    private Icon getCostLevelIcon() {
        return NumberInputIcon.fromConfig(
            AnvilCreatorConfig.COST_LEVEL_ICON,
            this,
            "<level>",
            () -> String.valueOf(costLevel),
            Languages.COMMAND_CREATE_INPUT_HINT_ANVIL_COST_LEVEL,
            input -> costLevel = Math.max(0, input.intValue())
        );
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(AnvilCreatorConfig.CONFIRM_ICON, event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_INGREDIENTS, BASE_SLOT, ADDITION_SLOT)) return;
            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;
            String baseId = resolveValidatedIngredient(event.getWhoClicked(), storedItems, BASE_SLOT);
            if (baseId == null) return;
            String additionId = resolveValidatedIngredient(event.getWhoClicked(), storedItems, ADDITION_SLOT);
            if (additionId == null) return;

            saveAndRegister((Player) event.getWhoClicked(), resultId, recipeConfig -> {
                recipeConfig.set("base", baseId);
                recipeConfig.set("addition", additionId);
                recipeConfig.set("cost_level", costLevel);
            });
        });
    }

    @Override
    public @Nullable String resolveIngredientId(@Nullable ItemStack item) {
        return StackedIngredientIdResolver.INSTANCE.resolveIngredientId(item);
    }

}
