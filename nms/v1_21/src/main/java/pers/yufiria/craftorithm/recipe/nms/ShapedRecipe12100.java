package pers.yufiria.craftorithm.recipe.nms;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.World;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.v1_21_R1.inventory.CraftItemStack;
import org.bukkit.craftbukkit.v1_21_R1.inventory.CraftRecipe;
import org.bukkit.craftbukkit.v1_21_R1.inventory.CraftShapedRecipe;
import org.bukkit.craftbukkit.v1_21_R1.util.CraftNamespacedKey;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.Map;

public final class ShapedRecipe12100 extends ShapedRecipes implements NmsShapedRecipe<CraftingInput> {

    private final NamespacedKey recipeKey;
    private final CustomShapedRecipePattern customPattern;
    private final ItemStack result;
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    ShapedRecipe12100(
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
    public boolean a(CraftingInput input, World world) {
        return matchesSince1_21(input, world.getWorld());
    }

    @Override
    public NonNullList<ItemStack> a(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.a(input.d().size(), ItemStack.l);
        applyDefaultAndCustomRemainders(input, (slot, item) -> remaining.set(slot, CraftItemStack.asNMSCopy(item)));
        return remaining;
    }

    @Override
    public CustomShapedRecipePattern customPattern() {
        return customPattern;
    }

    @Override
    public int inputWidth(CraftingInput craftingInput) {
        return craftingInput.f();
    }

    @Override
    public int inputHeight(CraftingInput craftingInput) {
        return craftingInput.g();
    }

    @Override
    public int inputSize(CraftingInput craftingInput) {
        return craftingInput.a();
    }

    @Override
    public int inputIngredientCount(CraftingInput craftingInput) {
        return craftingInput.e();
    }

    @Override
    public boolean isInputSlotEmpty(CraftingInput craftingInput, int slot) {
        return craftingInput.a(slot).e();
    }

    @Override
    public org.bukkit.inventory.ItemStack mirrorInputSlot(CraftingInput craftingInput, int slot) {
        return CraftItemStack.asCraftMirror(craftingInput.a(slot));
    }

    public static RecipeHolder<ShapedRecipes> fromBukkit(NamespacedKey recipeKey, ShapedRecipe shapedRecipe) {
        CraftShapedRecipe craftRecipe = CraftShapedRecipe.fromBukkitRecipe(shapedRecipe);
        Map<Character, RecipeChoice> bukkitIngredients = craftRecipe.getChoiceMap();
        String[] shape = CustomShapedRecipePattern.replaceUndefinedIngredients(craftRecipe.getShape(), bukkitIngredients);
        Map<Character, RecipeItemStack> nmsIngredients = NmsRecipeMatchUtils.buildNmsIngredientMap(
            bukkitIngredients,
            (recipeChoice) ->
                craftRecipe.toNMS(IngredientUtils.getBukkitChoice(recipeChoice), false)
        );
        ShapedRecipePattern pattern = ShapedRecipePattern.a(nmsIngredients, shape);
        CustomShapedRecipePattern customPattern = CustomShapedRecipePattern.fromShapeAndChoices(shape, bukkitIngredients);

        ShapedRecipes nmsShapedRecipe = new ShapedRecipe12100(
            recipeKey,
            craftRecipe.getGroup(),
            CraftRecipe.getCategory(craftRecipe.getCategory()),
            pattern,
            CraftItemStack.asNMSCopy(shapedRecipe.getResult()),
            customPattern
        );
        return new RecipeHolder<>(CraftNamespacedKey.toMinecraft(recipeKey), nmsShapedRecipe);
    }

    @Override
    public ShapedRecipe toBukkitRecipe(NamespacedKey id) {
        return (ShapedRecipe) cachedBukkitRecipe.get(() -> {
            CraftShapedRecipe recipe;
            CraftItemStack result = CraftItemStack.asCraftMirror(this.result);
            recipe = new CraftShapedRecipe(id, result, this);
            recipe.setGroup(this.c());
            recipe.setCategory(CraftRecipe.getCategory(this.d()));

            String[] shape = this.customPattern.shapeArray();
            if (shape != null) {
                recipe.shape(shape);
            }
            this.customPattern.applyIngredients(recipe::setIngredient);

            return recipe;
        });
    }
}
