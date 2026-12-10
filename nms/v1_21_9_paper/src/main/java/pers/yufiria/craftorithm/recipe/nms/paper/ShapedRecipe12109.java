package pers.yufiria.craftorithm.recipe.nms.paper;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.craftbukkit.inventory.CraftShapedRecipe;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.recipe.nms.CachedBukkitRecipe;
import pers.yufiria.craftorithm.recipe.nms.CustomShapedRecipePattern;
import pers.yufiria.craftorithm.recipe.nms.NmsShapedRecipe;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.Map;
import pers.yufiria.craftorithm.recipe.nms.NmsRecipeMatchUtils;

public final class ShapedRecipe12109 extends ShapedRecipe implements NmsShapedRecipe<CraftingInput> {

    private final NamespacedKey recipeKey;
    private final CustomShapedRecipePattern customPattern;
    private final ItemStack result;
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    ShapedRecipe12109(
        NamespacedKey recipeKey,
        String group,
        CraftingBookCategory category,
        ShapedRecipePattern pattern,
        ItemStack result,
        CustomShapedRecipePattern customPattern
    ) {
        super(group, category, pattern, result);
        this.recipeKey = recipeKey;
        this.result = result;
        this.customPattern = customPattern;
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
    public org.bukkit.inventory.ItemStack mirrorInputSlot(CraftingInput craftingInput, int slot) {
        return CraftItemStack.asCraftMirror(craftingInput.getItem(slot));
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return matchesSince1_21(input, level.getWorld());
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = CraftingRecipe.defaultCraftingReminder(input);
        applyRemainders(input, (slot, item) -> remaining.set(slot, CraftItemStack.asNMSCopy(item)));
        return remaining;
    }

    public static RecipeHolder<ShapedRecipe> fromBukkit(NamespacedKey recipeKey, org.bukkit.inventory.ShapedRecipe shapedRecipe) {
        CraftShapedRecipe craftRecipe = CraftShapedRecipe.fromBukkitRecipe(shapedRecipe);
        Map<Character, RecipeChoice> bukkitIngredients = craftRecipe.getChoiceMap();
        String[] shape = CustomShapedRecipePattern.replaceUndefinedIngredients(craftRecipe.getShape(), bukkitIngredients);
        Map<Character, Ingredient> nmsIngredients = NmsRecipeMatchUtils.buildNmsIngredientMap(bukkitIngredients, (recipeChoice) -> craftRecipe.toNMS(IngredientUtils.getBukkitChoice(recipeChoice), false));
        ShapedRecipePattern pattern = ShapedRecipePattern.of(nmsIngredients, shape);
        CustomShapedRecipePattern customPattern = CustomShapedRecipePattern.fromShapeAndChoices(shape, bukkitIngredients);
        ShapedRecipe nmsRecipe = new ShapedRecipe12109(recipeKey, craftRecipe.getGroup(), CraftRecipe.getCategory(craftRecipe.getCategory()), pattern, CraftItemStack.asNMSCopy(shapedRecipe.getResult()), customPattern);
        return new RecipeHolder<>(CraftRecipe.toMinecraft(recipeKey), nmsRecipe);
    }

    @Override
    public org.bukkit.inventory.ShapedRecipe toBukkitRecipe(NamespacedKey id) {
        return (org.bukkit.inventory.ShapedRecipe) cachedBukkitRecipe.get(() -> {
            CraftShapedRecipe recipe;
            org.bukkit.inventory.ItemStack result = CraftItemStack.asCraftMirror(this.result);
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
