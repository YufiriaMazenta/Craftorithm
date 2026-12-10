package pers.yufiria.craftorithm.recipe.nms.paper;

import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.craftbukkit.inventory.CraftShapelessRecipe;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.recipe.nms.CachedBukkitRecipe;
import pers.yufiria.craftorithm.recipe.nms.NmsShapelessRecipe;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.ArrayList;
import java.util.List;

public class ShapelessRecipe260300 extends ShapelessRecipe implements NmsShapelessRecipe<CraftingInput> {

    private final NamespacedKey recipeKey;
    private final List<RecipeChoice> customIngredients;
    private final ItemStackTemplate result;
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    ShapelessRecipe260300(NamespacedKey recipeKey, Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, ItemStackTemplate result, List<Ingredient> nmsIngredients, List<RecipeChoice> customIngredients) {
        super(commonInfo, bookInfo, result, nmsIngredients);
        this.recipeKey = recipeKey;
        this.customIngredients = customIngredients;
        this.result = result;
    }

    @Override
    public NamespacedKey recipeKey() {
        return recipeKey;
    }

    @Override
    public List<RecipeChoice> customIngredients() {
        return customIngredients;
    }

    @Override
    public int inputWidth(CraftingInput craftingInput) {
        return craftingInput.width();
    }

    @Override
    public int inputHeight(CraftingInput craftingInput) {
        return craftingInput.height();
    }

    @Override
    public int inputSize(CraftingInput craftingInput) {
        return craftingInput.size();
    }

    @Override
    public int inputIngredientCount(CraftingInput craftingInput) {
        return craftingInput.ingredientCount();
    }

    @Override
    public boolean isInputSlotEmpty(CraftingInput craftingInput, int slot) {
        return craftingInput.getItem(slot).isEmpty();
    }

    @Override
    public org.bukkit.inventory.ItemStack mirrorInputSlot(CraftingInput craftingInput, int slot) {
        return CraftItemStack.asBukkitMirror(craftingInput.getItem(slot));
    }

    @Override
    public boolean matches(CraftingInput craftinginput, Level level) {
        return matchesNms(craftinginput, level.getWorld());
    }

    @Override
    public NonNullList<net.minecraft.world.item.ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<net.minecraft.world.item.ItemStack> remaining = CraftingRecipe.defaultCraftingReminder(input);
        applyRemainders(input, (slot, item) -> remaining.set(slot, CraftItemStack.asNMSCopy(item)));
        return remaining;
    }

    @Override
    public org.bukkit.inventory.ShapelessRecipe toBukkitRecipe(NamespacedKey id) {
        return (org.bukkit.inventory.ShapelessRecipe) cachedBukkitRecipe.get(() -> {
            org.bukkit.inventory.ItemStack result = CraftItemStack.asBukkitMirror(this.result.create());
            CraftShapelessRecipe recipe = new CraftShapelessRecipe(id, result, this);
            recipe.setGroup(this.group());
            recipe.setCategory(CraftRecipe.getCategory(this.category()));
            for (RecipeChoice choice : this.customIngredients) {
                recipe.addIngredient(choice);
            }
            return recipe;
        });
    }

    public static RecipeHolder<ShapelessRecipe> fromBukkit(NamespacedKey recipeKey, org.bukkit.inventory.ShapelessRecipe shapelessRecipe) {
        List<RecipeChoice> bukkitIngredients = shapelessRecipe.getChoiceList();
        List<Ingredient> nmsIngredients = new ArrayList<>(bukkitIngredients.size());
        for (RecipeChoice recipeChoice : bukkitIngredients) {
            nmsIngredients.add(CraftRecipe.toIngredient(IngredientUtils.getBukkitChoice(recipeChoice), true));
        }
        ItemStackTemplate resultTemplate = ItemStackTemplate.fromNonEmptyStack(CraftItemStack.asNMSCopy(shapelessRecipe.getResult()));
        Recipe.CommonInfo commonInfo = new Recipe.CommonInfo(true);
        CraftingRecipe.CraftingBookInfo bookInfo = new CraftingRecipe.CraftingBookInfo(CraftRecipe.getCategory(shapelessRecipe.getCategory()), shapelessRecipe.getGroup());
        ShapelessRecipe nmsRecipe = new ShapelessRecipe260300(recipeKey, commonInfo, bookInfo, resultTemplate, nmsIngredients, bukkitIngredients);
        return new RecipeHolder<>(CraftNamespacedKey.toResourceKey(Registries.RECIPE, recipeKey), nmsRecipe);
    }
}
