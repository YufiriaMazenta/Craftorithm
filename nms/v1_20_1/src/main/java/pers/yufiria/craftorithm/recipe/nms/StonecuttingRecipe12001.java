package pers.yufiria.craftorithm.recipe.nms;

import net.minecraft.world.IInventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeItemStack;
import net.minecraft.world.item.crafting.RecipeStonecutting;
import net.minecraft.world.level.World;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.v1_20_R1.inventory.CraftItemStack;
import org.bukkit.craftbukkit.v1_20_R1.inventory.CraftStonecuttingRecipe;
import org.bukkit.craftbukkit.v1_20_R1.util.CraftNamespacedKey;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.StonecuttingRecipe;
import pers.yufiria.craftorithm.util.IngredientUtils;

public class StonecuttingRecipe12001 extends RecipeStonecutting implements NmsSingleItemRecipe<ItemStack> {
    private final NamespacedKey recipeKey;
    private final RecipeChoice ingredient;
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    StonecuttingRecipe12001(
        NamespacedKey recipeKey,
        String group,
        RecipeItemStack nmsIngredient,
        RecipeChoice ingredient,
        ItemStack result
    ) {
        super(CraftNamespacedKey.toMinecraft(recipeKey), group, nmsIngredient, result);
        this.recipeKey = recipeKey;
        this.ingredient = ingredient;
    }

    @Override
    public NamespacedKey recipeKey() {
        return recipeKey;
    }

    @Override
    public RecipeChoice ingredientChoice() {
        return ingredient;
    }

    @Override
    public boolean isItemEmpty(ItemStack item) {
        return item.b();
    }

    @Override
    public org.bukkit.inventory.ItemStack mirrorItem(ItemStack item) {
        return CraftItemStack.asCraftMirror(item);
    }

    @Override
    public boolean a(IInventory input, World world) {
        return matchesNms(input.a(0), world.getWorld());
    }

    @Override
    public Recipe toBukkitRecipe() {
        return cachedBukkitRecipe.get(() -> {
            NamespacedKey recipeKey = CraftNamespacedKey.fromMinecraft(this.c);
            CraftItemStack result = CraftItemStack.asCraftMirror(this.b);
            CraftStonecuttingRecipe recipe = new CraftStonecuttingRecipe(recipeKey, result, ingredient);
            recipe.setGroup(this.c());
            return recipe;
        });
    }

    public static RecipeStonecutting fromBukkit(NamespacedKey recipeKey, StonecuttingRecipe bukkitRecipe) {
        CraftStonecuttingRecipe craftRecipe = CraftStonecuttingRecipe.fromBukkitRecipe(bukkitRecipe);
        return new StonecuttingRecipe12001(
            recipeKey,
            craftRecipe.getGroup(),
            craftRecipe.toNMS(
                IngredientUtils.getBukkitChoice(craftRecipe.getInputChoice()), true
            ),
            craftRecipe.getInputChoice(),
            CraftItemStack.asNMSCopy(craftRecipe.getResult())
        );
    }

}
