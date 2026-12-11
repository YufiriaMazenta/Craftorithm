package pers.yufiria.craftorithm.ui.creator.vanillasmelting;

import crypticlib.ui.display.Icon;
import crypticlib.ui.display.MenuDisplay;
import crypticlib.ui.display.MenuLayout;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.item.NamespacedItemIdStack;
import pers.yufiria.craftorithm.recipe.SimpleRecipeTypes;
import pers.yufiria.craftorithm.ui.SmeltingMenuType;
import pers.yufiria.craftorithm.ui.StoredMenuUtils;
import pers.yufiria.craftorithm.ui.creator.RecipeCreator;
import pers.yufiria.craftorithm.ui.icon.NumberInputIcon;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 熔炼配方创建器
 * 熔炉/高炉/烟熏炉/营火共用此类, 差异部分由SmeltingMenuType提供
 */
public class VanillaSmeltingCreator extends RecipeCreator {

    private static final List<String> LAYOUT = List.of(
        "####O####",
        "#####FFF#",
        "##I#AFRK#",
        "#####FFF#",
        "##E#G#T##"
    );
    private static final int INGREDIENT_SLOT = 20;
    private static final int RESULT_SLOT = 24;

    protected final SmeltingMenuType smeltingType;
    protected float exp;
    protected int time;
    protected CookingRecipeBookCategoryIcon categoryIcon;

    public VanillaSmeltingCreator(
        @NotNull Player player,
        @Nullable String recipeId,
        @Nullable String recipeFileName,
        @NotNull SmeltingMenuType smeltingType
    ) {
        super(player, recipeId, recipeFileName);
        this.smeltingType = smeltingType;
        SmeltingMenuType.CreatorConfigs configs = smeltingType.creatorConfigs();
        this.exp = configs.defaultExp().value();
        this.time = configs.defaultTime().value();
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
                'G', () -> categoryIcon
            ))
        );
    }

    @Override
    protected SimpleRecipeTypes recipeType() {
        return smeltingType.recipeType();
    }

    private Icon getExpIcon() {
        return NumberInputIcon.fromConfig(
            smeltingType.creatorConfigs().expIcon(),
            this,
            "<exp>",
            () -> String.valueOf(exp),
            Languages.COMMAND_CREATE_INPUT_HINT_SMELTING_EXP,
            input -> exp = input.floatValue()
        );
    }

    private Icon getTimeIcon() {
        return NumberInputIcon.fromConfig(
            smeltingType.creatorConfigs().timeIcon(),
            this,
            "<time>",
            () -> String.valueOf(time),
            Languages.COMMAND_CREATE_INPUT_HINT_SMELTING_TIME,
            input -> time = Math.max(1, input.intValue())
        );
    }

    private Icon getConfirmIcon() {
        return createConfirmIcon(smeltingType.creatorConfigs().confirmIcon(), event -> {
            Map<Integer, ItemStack> storedItems = StoredMenuUtils.storedItems(event);
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_RESULT, RESULT_SLOT)) return;
            if (!requireNonAir(event.getWhoClicked(), storedItems, Languages.MENU_RECIPE_CREATOR_NULL_INGREDIENTS, INGREDIENT_SLOT)) return;
            NamespacedItemIdStack resultId = resolveValidatedResult(event.getWhoClicked(), storedItems, RESULT_SLOT);
            if (resultId == null) return;
            String ingredientId = resolveValidatedIngredient(event.getWhoClicked(), storedItems, INGREDIENT_SLOT);
            if (ingredientId == null) return;

            saveAndRegister((Player) event.getWhoClicked(), resultId, recipeConfig -> {
                recipeConfig.set("ingredient", ingredientId);
                recipeConfig.set("exp", exp);
                recipeConfig.set("time", time);
                recipeConfig.set("recipe_book_category", categoryIcon.category().name().toLowerCase(Locale.ROOT));
            });
        });
    }

}
