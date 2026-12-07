package pers.yufiria.craftorithm.ui.display;

import crypticlib.CrypticLibBukkit;
import crypticlib.CrypticLibPlugin;
import crypticlib.MinecraftVersion;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.ui.menu.Menu;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import pers.yufiria.craftorithm.config.PluginConfigs;
import pers.yufiria.craftorithm.recipe.*;
import pers.yufiria.craftorithm.recipe.BrewingRecipe;
import pers.yufiria.craftorithm.recipe.anvil.AnvilRecipe;
import pers.yufiria.craftorithm.ui.display.anvil.AnvilDisplayMenu;
import pers.yufiria.craftorithm.ui.display.vanillabrewing.VanillaBrewingDisplayMenu;
import pers.yufiria.craftorithm.ui.display.vanillashaped.VanillaShapedDisplayMenu;
import pers.yufiria.craftorithm.ui.display.vanillashapeless.VanillaShapelessDisplayMenu;
import pers.yufiria.craftorithm.ui.display.vanillasmelting.VanillaSmeltingDisplayMenu;
import pers.yufiria.craftorithm.ui.display.vanillasmithing.VanillaSmithingDisplayMenu;
import pers.yufiria.craftorithm.ui.display.vanillastonecutting.VanillaStonecuttingDisplayMenu;

import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

@LifecycleTaskConfig(schedules = @LifecycleSchedule(phase = LifecyclePhase.ENABLE))
public enum RecipeDisplayManager implements LifecycleTask {

    INSTANCE;
    public static final String ICON_TYPE_RESULT = "result";
    private final Map<RecipeType, BiFunction<Player, Recipe, Menu>> recipeDisplayMap = new RecipeTypeMap<>();

    public void addRecipeDisplay(RecipeType recipeType, BiFunction<Player, Recipe, Menu> displayFactory) {
        recipeDisplayMap.put(recipeType, displayFactory);
    }

    public void removeRecipeDisplay(RecipeType recipeType) {
        recipeDisplayMap.remove(recipeType);
    }

    public Optional<BiFunction<Player, Recipe, Menu>> getRecipeDisplayFactory(RecipeType recipeType) {
        return Optional.ofNullable(recipeDisplayMap.get(recipeType));
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifeCycle) {
        registerDefRecipeDisplay();
    }

    private void registerDefRecipeDisplay() {
        addRecipeDisplay(SimpleRecipeTypes.VANILLA_SHAPED, (player, recipe) -> {
            VanillaShapedDisplayMenu shapedDisplayMenu = new VanillaShapedDisplayMenu(player, (ShapedRecipe) recipe);
            shapedDisplayMenu.openMenu();
            return shapedDisplayMenu;
        });
        addRecipeDisplay(SimpleRecipeTypes.VANILLA_SHAPELESS, (player, recipe) -> {
            VanillaShapelessDisplayMenu shapelessDisplayMenu = new VanillaShapelessDisplayMenu(player, (ShapelessRecipe) recipe);
            shapelessDisplayMenu.openMenu();
            return shapelessDisplayMenu;
        });
        BiFunction<Player, Recipe, Menu> smeltingFactory = (player, recipe) -> {
            VanillaSmeltingDisplayMenu smeltingDisplayMenu = new VanillaSmeltingDisplayMenu(player, (CookingRecipe<?>) recipe);
            smeltingDisplayMenu.openMenu();
            return smeltingDisplayMenu;
        };
        addRecipeDisplay(SimpleRecipeTypes.VANILLA_SMELTING_FURNACE, smeltingFactory);
        addRecipeDisplay(SimpleRecipeTypes.VANILLA_SMELTING_BLAST, smeltingFactory);
        addRecipeDisplay(SimpleRecipeTypes.VANILLA_SMELTING_SMOKER, smeltingFactory);
        addRecipeDisplay(SimpleRecipeTypes.VANILLA_SMELTING_CAMPFIRE, smeltingFactory);
        BiFunction<Player, Recipe, Menu> smithingFactory = (player, recipe) -> {
            VanillaSmithingDisplayMenu smithingDisplayMenu = new VanillaSmithingDisplayMenu(player, (SmithingRecipe) recipe);
            smithingDisplayMenu.openMenu();
            return smithingDisplayMenu;
        };
        addRecipeDisplay(SimpleRecipeTypes.VANILLA_SMITHING_TRANSFORM, smithingFactory);
        addRecipeDisplay(SimpleRecipeTypes.VANILLA_STONECUTTING, (player, recipe) -> {
            VanillaStonecuttingDisplayMenu stonecuttingDisplayMenu = new VanillaStonecuttingDisplayMenu(player, (StonecuttingRecipe) recipe);
            stonecuttingDisplayMenu.openMenu();
            return stonecuttingDisplayMenu;
        });
        if (RecipeManager.INSTANCE.supportBrewingRecipe()) {
            addRecipeDisplay(SimpleRecipeTypes.VANILLA_BREWING, (player, recipe) -> {
                if (recipe instanceof BrewingRecipe brewingRecipe) {
                    VanillaBrewingDisplayMenu vanillaBrewingDisplay = new VanillaBrewingDisplayMenu(player, brewingRecipe);
                    vanillaBrewingDisplay.openMenu();
                    return vanillaBrewingDisplay;
                }
                if (MinecraftVersion.current().before(MinecraftVersion.V26_3)) {
                    return null;
                }
                if (!CrypticLibBukkit.isPaper()) {
                    //Spigot的BrewingRecipe现在根本没用，直接返回
                    return null;
                }
                if (recipe instanceof org.bukkit.inventory.BrewingRecipe bukkitBrewingRecipe) {
                    VanillaBrewingDisplayMenu vanillaBrewingDisplay = new VanillaBrewingDisplayMenu(
                        player,
                        BrewingRecipe.fromPaperBrewingRecipe(bukkitBrewingRecipe)
                    );
                    vanillaBrewingDisplay.openMenu();
                    return vanillaBrewingDisplay;
                }
                return null;
            });
        }
        if (PluginConfigs.RECIPE_ENABLE_ANVIL_RECIPE.value()) {
            addRecipeDisplay(SimpleRecipeTypes.ANVIL, (player, recipe) -> {
                AnvilDisplayMenu anvilDisplayMenu = new AnvilDisplayMenu(player, (AnvilRecipe) recipe);
                anvilDisplayMenu.openMenu();
                return anvilDisplayMenu;
            });
        }
    }


}

