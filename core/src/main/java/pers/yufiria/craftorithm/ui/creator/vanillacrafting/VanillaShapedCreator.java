package pers.yufiria.craftorithm.ui.creator.vanillacrafting;

import crypticlib.ui.display.Icon;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import crypticlib.util.ItemHelper;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.recipe.CraftingBookCategory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.config.menu.creator.VanillaShapedCreatorConfig;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.creator.RecipeCreator;
import pers.yufiria.craftorithm.util.LangUtils;
import pers.yufiria.craftorithm.util.RecipeUtils;

import java.util.*;

public final class VanillaShapedCreator extends RecipeCreator {

    private static final List<String> LAYOUT = List.of(
        "####O####",
        "#123#***#",
        "#456A* K#",
        "#789#***#",
        "####C####"
    );
    private static final int[] INGREDIENT_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int RESULT_SLOT = 24;

    public VanillaShapedCreator(@NotNull Player player, @Nullable String recipeId, @Nullable String recipeFileName) {
        super(player, recipeId, recipeFileName);
        this.display = new MenuDisplay(
            VanillaShapedCreatorConfig.TITLE.value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(VanillaShapedCreatorConfig.FRAME_ICON),
                'K', () -> getResultSaveAllComponentsIcon(VanillaShapedCreatorConfig.RESULT_SAVE_ALL_COMPONENTS_ICON),
                'O', () -> getAutoDiscoverIcon(VanillaShapedCreatorConfig.AUTO_DISCOVER_ICON),
                '*', translatableIconCreator(VanillaShapedCreatorConfig.RESULT_FRAME_ICON),
                'A', this::getConfirmIcon,
                'C', () -> new RecipeBookCategoryIcon(
                    VanillaShapedCreatorConfig.CATEGORY_ICON_MISC,
                    VanillaShapedCreatorConfig.CATEGORY_ICON_BUILDING,
                    VanillaShapedCreatorConfig.CATEGORY_ICON_REDSTONE,
                    VanillaShapedCreatorConfig.CATEGORY_ICON_EQUIPMENT
                )
            ))
        );
    }

    @Override
    protected RecipeType recipeType() {
        return SimpleRecipeTypes.VANILLA_SHAPED;
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(VanillaShapedCreatorConfig.CONFIRM_ICON, event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;

            List<String> ingredientIds = new ArrayList<>(INGREDIENT_SLOTS.length);
            boolean hasIngredient = false;
            for (int slot : INGREDIENT_SLOTS) {
                ItemStack source = storedItems.get(slot);
                String id = ItemHelper.isAir(source) ? null : resolveIngredientId(source);
                if (id != null) {
                    hasIngredient = true;
                }
                ingredientIds.add(id);
            }
            if (!hasIngredient) {
                LangUtils.sendLang(event.getWhoClicked(), Languages.MENU_RECIPE_CREATOR_NULL_RESULT);
                return;
            }

            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;

            RecipeUtils.ShapedGrid shapedGrid = RecipeUtils.buildShapedGrid(ingredientIds);
            if (shapedGrid.shape().isEmpty()) {
                LangUtils.sendLang(event.getWhoClicked(), Languages.MENU_RECIPE_CREATOR_NULL_RESULT);
                return;
            }

            Icon categoryIconOrNull = getIcon(40).orElse(null);
            CraftingBookCategory category = categoryIconOrNull instanceof RecipeBookCategoryIcon categoryIcon
                ? categoryIcon.category()
                : CraftingBookCategory.MISC;

            saveAndRegister((Player) event.getWhoClicked(), resultId, recipeConfig -> {
                recipeConfig.set("shape", shapedGrid.shape());
                recipeConfig.set("ingredients", shapedGrid.ingredientIdMap());
                recipeConfig.set("recipe_book_category", category.name().toLowerCase(Locale.ROOT));
            });
        });
    }

}