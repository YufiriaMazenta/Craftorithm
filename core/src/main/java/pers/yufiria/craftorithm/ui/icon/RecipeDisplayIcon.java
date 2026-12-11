package pers.yufiria.craftorithm.ui.icon;

import crypticlib.script.compile.CompiledScript;
import crypticlib.ui.display.Icon;
import crypticlib.ui.display.IconDisplay;
import crypticlib.ui.menu.Menu;
import crypticlib.ui.util.MenuHelper;
import crypticlib.util.ItemHelper;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.meta.ItemMeta;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.permission.Permissions;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.RecipeTypeRegistry;
import pers.yufiria.craftorithm.recipe.RecipeType;
import pers.yufiria.craftorithm.ui.display.RecipeDisplayManager;
import pers.yufiria.craftorithm.ui.editor.RecipeEditorManager;
import pers.yufiria.craftorithm.util.LangUtils;

import java.util.*;
import java.util.function.BiFunction;

public class RecipeDisplayIcon extends ActionIcon {

    private NamespacedKey recipeKey;
    private Recipe recipe;
    private RecipeType recipeType;
    private final ClickType viewClick;
    private final ClickType editClick;
    private final List<String> extraLore;

    public RecipeDisplayIcon(NamespacedKey recipeKey, List<String> extraLore, ClickType viewClick, ClickType editClick) {
        this(recipeKey, extraLore, viewClick, editClick, Collections.emptyMap());
    }

    public RecipeDisplayIcon(
        NamespacedKey recipeKey,
        List<String> extraLore,
        ClickType viewClick,
        ClickType editClick,
        Map<ClickType, CompiledScript> actions
    ) {
        super(new IconDisplay(Material.AIR), actions);
        this.recipeKey = recipeKey;
        this.viewClick = viewClick;
        this.editClick = editClick;
        this.extraLore = extraLore;
        setRecipeKey(recipeKey);
    }

    @Override
    public ItemStack display() {
        if (recipe == null) {
            return new ItemStack(Material.AIR);
        }
        ItemStack displayItem = recipe.getResult().clone();
        if (ItemHelper.isAir(displayItem) || extraLore.isEmpty()) {
            return displayItem;
        }
        ItemMeta itemMeta = displayItem.getItemMeta();
        if (itemMeta == null) {
            return displayItem;
        }
        List<String> lore = itemMeta.getLore();
        int extraSize = extraLore.size();
        if (lore != null) {
            for (int i = 0; i < extraSize; i++) {
                lore.add(parseIconText(extraLore.get(i)));
            }
        } else {
            lore = new ArrayList<>(extraSize);
            for (int i = 0; i < extraSize; i++) {
                lore.add(parseIconText(extraLore.get(i)));
            }
        }
        itemMeta.setLore(lore);
        displayItem.setItemMeta(itemMeta);
        return displayItem;
    }

    @Override
    public Icon onClick(InventoryClickEvent event) {
        if (recipe == null) {
            return this;
        }
        Player whoClicked = ((Player) event.getWhoClicked());
        ClickType click = event.getClick();
        Optional<Menu> openingMenuOpt = MenuHelper.getOpeningMenu(whoClicked);
        Menu openingMenu = openingMenuOpt.orElse(null);
        if (click == viewClick) {
            Optional<BiFunction<Player, Recipe, Menu>> displayFactoryOpt = RecipeDisplayManager.INSTANCE.getRecipeDisplayFactory(recipeType);
            displayFactoryOpt.ifPresentOrElse(displayFactory -> {
                Menu willOpenMenu = displayFactory.apply(whoClicked, recipe);
                willOpenMenu.setParentMenu(openingMenu);
            }, () -> {
                LangUtils.sendLang(whoClicked, Languages.COMMAND_DISPLAY_UNSUPPORTED_RECIPE_TYPE);
            });
        } else if (click == editClick) {
            if (!whoClicked.hasPermission(Permissions.RECIPE_EDIT)) {
                return this;
            }
            RecipeEditorManager.INSTANCE.getEditorFactory(recipeType).ifPresent(editorFactory -> {
                Menu editor = editorFactory.apply(whoClicked, recipeKey, recipe);
                editor.setParentMenu(openingMenu);
            });
        }
        runActions(event, this.actions);
        return this;
    }

    public NamespacedKey recipeKey() {
        return recipeKey;
    }

    public void setRecipeKey(NamespacedKey recipeKey) {
        setRecipe(recipeKey, recipeKey != null ? RecipeManager.INSTANCE.getRecipe(recipeKey) : null);
    }

    public void setRecipe(NamespacedKey recipeKey, Recipe recipe) {
        this.recipeKey = recipeKey;
        this.recipe = recipe;
        this.recipeType = recipe != null ? RecipeTypeRegistry.INSTANCE.typeOf(recipe) : null;
    }

}
