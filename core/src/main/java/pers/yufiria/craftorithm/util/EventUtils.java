package pers.yufiria.craftorithm.util;

import crypticlib.CrypticLibBukkit;
import crypticlib.util.InventoryViewHelper;
import crypticlib.util.ItemHelper;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.CampfireStartEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.anvil.AnvilRecipe;
import pers.yufiria.craftorithm.recipe.anvil.AnvilRecipeHandler;

import java.util.Optional;

public class EventUtils {

    private static final boolean HAS_CRAFTER_CRAFT_EVENT = getHasCrafterCraftEvent();
    public static final Boolean hasCrafterCraftEvent = HAS_CRAFTER_CRAFT_EVENT;

    private static boolean getHasCrafterCraftEvent() {
        try {
            Class.forName("org.bukkit.event.block.CrafterCraftEvent");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public static boolean isCraftorithmRecipeEvent(Event event) {
        return getCraftorithmRecipeKey(event) != null;
    }

    public static @Nullable NamespacedKey getCraftorithmRecipeKey(Event event) {
        Recipe recipe = null;
        switch (event) {
            case CraftItemEvent craftItemEvent -> recipe = craftItemEvent.getRecipe();
            case PrepareItemCraftEvent prepareItemCraftEvent -> recipe = prepareItemCraftEvent.getRecipe();
            case PrepareSmithingEvent prepareSmithingEvent -> recipe = prepareSmithingEvent.getInventory().getRecipe();
            case SmithItemEvent smithItemEvent -> recipe = smithItemEvent.getInventory().getRecipe();
            case FurnaceSmeltEvent furnaceSmeltEvent -> {
                if (CrypticLibBukkit.isPaper()) {
                    recipe = furnaceSmeltEvent.getRecipe();
                } else {
                    //非paper端读取不到配方信息
                    return null;
                }
            }
            case FurnaceStartSmeltEvent furnaceStartSmeltEvent -> recipe = furnaceStartSmeltEvent.getRecipe();
            case CampfireStartEvent campfireStartEvent -> recipe = campfireStartEvent.getRecipe();
            case BlockCookEvent blockCookEvent -> recipe = blockCookEvent.getRecipe();
            case InventoryClickEvent clickEvent -> {
                Inventory clickedInventory = clickEvent.getClickedInventory();
                if (clickedInventory == null) {
                    return null;
                }
                switch (clickedInventory) {
                    case CraftingInventory craftingInventory -> recipe = craftingInventory.getRecipe();
                    case SmithingInventory smithingInventory -> recipe = smithingInventory.getRecipe();
                    case AnvilInventory anvilInventory -> {
                        return matchAnvilRecipeKey(anvilInventory, clickEvent);
                    }
                    default -> {
                        return null;
                    }
                }
            }
            case PrepareAnvilEvent prepareAnvilEvent -> {
                return matchAnvilRecipeKey(prepareAnvilEvent.getInventory(), prepareAnvilEvent);
            }
            case null -> {
                return null;
            }
            default -> {
                if (HAS_CRAFTER_CRAFT_EVENT && event instanceof CrafterCraftEvent crafterCraftEvent) {
                    recipe = crafterCraftEvent.getRecipe();
                }
            }
        }
        return getCraftorithmRecipeKey(recipe);
    }

    private static @Nullable NamespacedKey matchAnvilRecipeKey(AnvilInventory anvilInventory, InventoryEvent event) {
        if (!PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value()) {
            return null;
        }
        ItemStack base = anvilInventory.getItem(0);
        ItemStack addition = anvilInventory.getItem(1);
        if (ItemHelper.isAir(base) || ItemHelper.isAir(addition)) {
            return null;
        }
        Player player = getViewerOrNull(event);
        if (player == null) {
            return null;
        }
        AnvilRecipe anvilRecipe = AnvilRecipeHandler.INSTANCE.matchAnvilRecipe(base, addition, player.getWorld());
        return anvilRecipe != null ? anvilRecipe.getKey() : null;
    }

    public static @Nullable NamespacedKey getCraftorithmRecipeKey(@Nullable Recipe recipe) {
        if (recipe == null) {
            return null;
        }
        NamespacedKey recipeKey = RecipeManager.INSTANCE.getRecipeKey(recipe);
        return isCraftorithmRecipeKey(recipeKey) ? recipeKey : null;
    }

    public static boolean isCraftorithmRecipeKey(@Nullable NamespacedKey recipeKey) {
        return recipeKey != null && recipeKey.getNamespace().equals(RecipeManager.INSTANCE.PLUGIN_RECIPE_NAMESPACE);
    }

    public static @Nullable Player getViewerOrNull(InventoryEvent event) {
        HumanEntity viewing = InventoryViewHelper.getViewingPlayer(InventoryViewHelper.getInventoryView(event));
        return viewing instanceof Player player ? player : null;
    }

    public static Optional<Player> getViewer(InventoryEvent event) {
        return Optional.ofNullable(getViewerOrNull(event));
    }

}
