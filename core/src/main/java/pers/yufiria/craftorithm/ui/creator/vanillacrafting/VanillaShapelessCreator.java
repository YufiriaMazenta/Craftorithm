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
import pers.yufiria.craftorithm.config.menu.creator.VanillaShapelessCreatorConfig;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.creator.RecipeCreator;
import pers.yufiria.craftorithm.util.LangUtils;

import java.util.*;

public class VanillaShapelessCreator extends RecipeCreator {

    private static final List<String> LAYOUT = List.of(
        "####O####",
        "#123#***#",
        "#456A* K#",
        "#789#***#",
        "####C####"
    );
    private static final int[] INGREDIENT_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int RESULT_SLOT = 24;

    public VanillaShapelessCreator(@NotNull Player player, @Nullable String recipeId, @Nullable String recipeFileName) {
        super(player, recipeId, recipeFileName);
        this.display = new MenuDisplay(
            VanillaShapelessCreatorConfig.TITLE.value(),
            new MenuLayout(LAYOUT, () -> Map.of(
                '#', translatableIconCreator(VanillaShapelessCreatorConfig.FRAME_ICON),
                'K', () -> getResultSaveAllComponentsIcon(VanillaShapelessCreatorConfig.RESULT_SAVE_ALL_COMPONENTS_ICON),
                'O', () -> getAutoDiscoverIcon(VanillaShapelessCreatorConfig.AUTO_DISCOVER_ICON),
                '*', translatableIconCreator(VanillaShapelessCreatorConfig.RESULT_FRAME_ICON),
                'A', this::getConfirmIcon,
                'C', () -> new RecipeBookCategoryIcon(
                    VanillaShapelessCreatorConfig.CATEGORY_ICON_MISC,
                    VanillaShapelessCreatorConfig.CATEGORY_ICON_BUILDING,
                    VanillaShapelessCreatorConfig.CATEGORY_ICON_REDSTONE,
                    VanillaShapelessCreatorConfig.CATEGORY_ICON_EQUIPMENT
                )
            ))
        );
    }

    @Override
    protected RecipeType recipeType() {
        return SimpleRecipeTypes.VANILLA_SHAPELESS;
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(VanillaShapelessCreatorConfig.CONFIRM_ICON, event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;

            List<String> ingredientIds = new ArrayList<>();
            boolean hasNonNull = false;
            for (int slot : INGREDIENT_SLOTS) {
                ItemStack source = storedItems.get(slot);
                if (!ItemHelper.isAir(source)) {
                    String id = resolveIngredientId(source);
                    if (id != null) {
                        hasNonNull = true;
                    }
                    ingredientIds.add(id);
                }
            }
            if (!hasNonNull) {
                LangUtils.sendLang(event.getWhoClicked(), Languages.MENU_RECIPE_CREATOR_NULL_INGREDIENTS);
                return;
            }

            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;

            Icon categoryIconOrNull = getIcon(40).orElse(null);
            CraftingBookCategory category = categoryIconOrNull instanceof RecipeBookCategoryIcon categoryIcon
                ? categoryIcon.category()
                : CraftingBookCategory.MISC;

            saveAndRegister((Player) event.getWhoClicked(), resultId, recipeConfig -> {
                recipeConfig.set("ingredients", ingredientIds);
                recipeConfig.set("recipe_book_category", category.name().toLowerCase(Locale.ROOT));
            });
        });
    }

}
