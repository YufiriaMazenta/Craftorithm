package pers.yufiria.craftorithm.recipe.nms;

import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.InventoryCrafting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.World;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.v1_20_R4.inventory.CraftItemStack;
import org.bukkit.craftbukkit.v1_20_R4.inventory.CraftRecipe;
import org.bukkit.craftbukkit.v1_20_R4.inventory.CraftShapedRecipe;
import org.bukkit.craftbukkit.v1_20_R4.util.CraftNamespacedKey;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.Map;

public final class ShapedRecipe12005 extends ShapedRecipes implements NmsShapedRecipe<InventoryCrafting> {

    private final NamespacedKey recipeKey;
    private final CustomShapedRecipePattern customPattern;
    private final ItemStack result;
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    ShapedRecipe12005(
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
    public boolean a(InventoryCrafting inventorycrafting, World world) {
        return matchesBefore1_21(inventorycrafting, world.getWorld());
    }

    @Override
    public NonNullList<ItemStack> a(InventoryCrafting inventorycrafting) {
        NonNullList<ItemStack> remaining = NonNullList.a(inventorycrafting.b(), ItemStack.l);
        applyDefaultAndCustomRemainders(inventorycrafting, (slot, item) -> remaining.set(slot, CraftItemStack.asNMSCopy(item)));
        return remaining;
    }

    @Override
    public int inputWidth(InventoryCrafting craftingInput) {
        return craftingInput.f();
    }

    @Override
    public int inputHeight(InventoryCrafting craftingInput) {
        return craftingInput.g();
    }

    @Override
    public int inputSize(InventoryCrafting craftingInput) {
        return craftingInput.b();
    }

    @Override
    public boolean isInputSlotEmpty(InventoryCrafting craftingInput, int slot) {
        return craftingInput.a(slot).e();
    }

    @Override
    public org.bukkit.inventory.ItemStack mirrorInputSlot(InventoryCrafting craftingInput, int slot) {
        return CraftItemStack.asCraftMirror(craftingInput.a(slot));
    }

    public static RecipeHolder<ShapedRecipes> fromBukkit(NamespacedKey recipeKey, ShapedRecipe shapedRecipe) {
        CraftShapedRecipe craftRecipe = CraftShapedRecipe.fromBukkitRecipe(shapedRecipe);
        Map<Character, RecipeChoice> bukkitIngredients = craftRecipe.getChoiceMap();
        String[] shape = CustomShapedRecipePattern.replaceUndefinedIngredients(craftRecipe.getShape(), bukkitIngredients);
        CustomShapedRecipePattern customPattern = CustomShapedRecipePattern.fromShapeAndChoices(shape, bukkitIngredients);

        Map<Character, RecipeItemStack> nmsIngredients = NmsRecipeMatchUtils.buildNmsIngredientMap(
            bukkitIngredients,
            (recipeChoice) ->
                craftRecipe.toNMS(IngredientUtils.getBukkitChoice(recipeChoice), false)
        );
        ShapedRecipePattern pattern = ShapedRecipePattern.a(nmsIngredients, shape);

        ShapedRecipes nmsShapedRecipe = new ShapedRecipe12005(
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
