package pers.yufiria.craftorithm.ui.editor.vanillasmelting;

import crypticlib.ui.display.Icon;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.ui.SmeltingMenuType;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.creator.vanillasmelting.CookingRecipeBookCategoryIcon;
import pers.yufiria.craftorithm.ui.editor.RecipeEditor;
import pers.yufiria.craftorithm.ui.icon.NumberInputIcon;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 烧炼配方编辑器
 * 熔炉/高炉/烟熏炉/营火共用此类, 差异部分由SmeltingMenuType提供
 */
public class SmeltingEditor extends RecipeEditor {

    private static final List<String> LAYOUT = List.of(
        "B###O###D",
        "#####FFF#",
        "##I#AFRK#",
        "#####FFF#",
        "##E#G#T##"
    );
    private static final int INGREDIENT_SLOT = 20;
    private static final int RESULT_SLOT = 24;

    protected final SmeltingMenuType smeltingType;
    protected final CookingRecipe<?> cookingRecipe;
    protected float exp;
    protected int time;
    protected final CookingRecipeBookCategoryIcon categoryIcon;

    public SmeltingEditor(
        @NotNull Player player,
        @NotNull NamespacedKey recipeKey,
        @NotNull CookingRecipe<?> recipe,
        @NotNull SmeltingMenuType smeltingType
    ) {
        super(player, recipeKey, recipeKey.toString());
        this.smeltingType = smeltingType;
        this.cookingRecipe = recipe;
        this.exp = recipe.getExperience();
        this.time = recipe.getCookingTime();
        SmeltingMenuType.EditorConfigs configs = smeltingType.editorConfigs();
        this.categoryIcon = new CookingRecipeBookCategoryIcon(
            configs.categoryIconFood(), configs.categoryIconBlocks(), configs.categoryIconMisc()
        );
        this.display = new MenuDisplay(
            configs.title().value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(configs.frameIcon()),
                'K', () -> getResultSaveAllComponentsIcon(configs.resultSaveAllComponentsIcon()),
                'O', () -> getAutoDiscoverIcon(configs.autoDiscoverIcon()),
                'A', this::getConfirmIcon,
                'E', this::getExpIcon,
                'T', this::getTimeIcon,
                'F', translatableIconCreator(configs.resultFrameIcon()),
                'B', () -> getBackIcon(configs.backIcon()),
                'G', () -> categoryIcon,
                'D', () -> getDeleteIcon(configs.deleteIcon())
            ))
        );
    }

    @Override
    protected void fillRecipeData(Inventory inventory) {
        inventory.setItem(INGREDIENT_SLOT, cookingRecipe.getInput().clone());
        inventory.setItem(RESULT_SLOT, cookingRecipe.getResult().clone());
        categoryIcon.setCategory(cookingRecipe.getCategory());
    }

    private Icon getExpIcon() {
        return NumberInputIcon.fromConfig(
            smeltingType.editorConfigs().expIcon(),
            this,
            "<exp>",
            () -> String.valueOf(exp),
            Languages.COMMAND_CREATE_INPUT_HINT_SMELTING_EXP,
            input -> exp = input.floatValue()
        );
    }

    private Icon getTimeIcon() {
        return NumberInputIcon.fromConfig(
            smeltingType.editorConfigs().timeIcon(),
            this,
            "<time>",
            () -> String.valueOf(time),
            Languages.COMMAND_CREATE_INPUT_HINT_SMELTING_TIME,
            input -> time = Math.max(1, input.intValue())
        );
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(smeltingType.editorConfigs().confirmIcon(), event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_INGREDIENTS, INGREDIENT_SLOT)) return;

            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;
            String ingredientId = resolveValidatedIngredient(event.getWhoClicked(), storedItems, INGREDIENT_SLOT);
            if (ingredientId == null) return;

            saveEdit((Player) event.getWhoClicked(), configWrapper -> {
                configWrapper.set("result", resultId.toString());
                configWrapper.set("ingredient", ingredientId);
                configWrapper.set("exp", exp);
                configWrapper.set("time", time);
                configWrapper.set("recipe_book_category", categoryIcon.category().name().toLowerCase(Locale.ROOT));
            });
        });
    }

}
