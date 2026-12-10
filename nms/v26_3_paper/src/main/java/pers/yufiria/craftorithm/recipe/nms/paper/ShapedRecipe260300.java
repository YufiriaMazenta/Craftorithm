package pers.yufiria.craftorithm.recipe.nms.paper;

import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.craftbukkit.inventory.CraftShapedRecipe;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.recipe.nms.CachedBukkitRecipe;
import pers.yufiria.craftorithm.recipe.nms.CustomShapedRecipePattern;
import pers.yufiria.craftorithm.recipe.nms.NmsShapedRecipe;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.Map;
import pers.yufiria.craftorithm.recipe.nms.NmsRecipeMatchUtils;

public final class ShapedRecipe260300 extends ShapedRecipe implements NmsShapedRecipe<CraftingInput> {

    private final NamespacedKey recipeKey;
    private final CustomShapedRecipePattern customPattern;
    private final ItemStackTemplate result;
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    ShapedRecipe260300(
        NamespacedKey recipeKey,
        Recipe.CommonInfo commonInfo,
        CraftingRecipe.CraftingBookInfo bookInfo,
        ShapedRecipePattern pattern,
        ItemStackTemplate result,
        CustomShapedRecipePattern customPattern
    ) {
        super(commonInfo, bookInfo, pattern, result);
        this.recipeKey = recipeKey;
        this.customPattern = customPattern;
        this.result = result;
    }

    @Override
    public NamespacedKey recipeKey() {
        return recipeKey;
    }

    @Override
    public CustomShapedRecipePattern customPattern() {
        return customPattern;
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
    public ItemStack mirrorInputSlot(CraftingInput craftingInput, int slot) {
        return CraftItemStack.asBukkitMirror(craftingInput.getItem(slot));
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return matchesSince1_21(input, level.getWorld());
    }

    @Override
    public NonNullList<net.minecraft.world.item.ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<net.minecraft.world.item.ItemStack> remaining = CraftingRecipe.defaultCraftingReminder(input);
        applyRemainders(input, (slot, item) -> remaining.set(slot, CraftItemStack.asNMSCopy(item)));
        return remaining;
    }

    public static RecipeHolder<ShapedRecipe> fromBukkit(NamespacedKey recipeKey, org.bukkit.inventory.ShapedRecipe shapedRecipe) {
        Map<Character, RecipeChoice> bukkitIngredients = shapedRecipe.getChoiceMap();
        String[] shape = CustomShapedRecipePattern.replaceUndefinedIngredients(shapedRecipe.getShape(), bukkitIngredients);
        Map<Character, Ingredient> nmsIngredients = NmsRecipeMatchUtils.buildNmsIngredientMap(bukkitIngredients, (recipeChoice) -> CraftRecipe.toIngredient(IngredientUtils.getBukkitChoice(recipeChoice), false));
        ShapedRecipePattern pattern = ShapedRecipePattern.of(nmsIngredients, shape);
        CustomShapedRecipePattern customPattern = CustomShapedRecipePattern.fromShapeAndChoices(shape, bukkitIngredients);

        ItemStackTemplate resultTemplate = ItemStackTemplate.fromNonEmptyStack(CraftItemStack.asNMSCopy(shapedRecipe.getResult()));
        Recipe.CommonInfo commonInfo = new Recipe.CommonInfo(true);
        CraftingRecipe.CraftingBookInfo bookInfo = new CraftingRecipe.CraftingBookInfo(CraftRecipe.getCategory(shapedRecipe.getCategory()), shapedRecipe.getGroup());
        ShapedRecipe nmsRecipe = new ShapedRecipe260300(recipeKey, commonInfo, bookInfo, pattern, resultTemplate, customPattern);
        return new RecipeHolder<>(CraftNamespacedKey.toResourceKey(Registries.RECIPE, recipeKey), nmsRecipe);
    }

    @Override
    public org.bukkit.inventory.ShapedRecipe toBukkitRecipe(NamespacedKey id) {
        return (org.bukkit.inventory.ShapedRecipe) cachedBukkitRecipe.get(() -> {
            CraftShapedRecipe recipe;
            ItemStack result = CraftItemStack.asBukkitMirror(this.result.create());
            recipe = new CraftShapedRecipe(id, result, this);
            recipe.setGroup(this.group());
            recipe.setCategory(CraftRecipe.getCategory(this.category()));
            String[] shape = this.customPattern.shapeArray();
            if (shape != null) {
                recipe.shape(shape);
            }
            this.customPattern.applyIngredients(recipe::setIngredient);
            return recipe;
        });
    }
}
