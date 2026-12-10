package pers.yufiria.craftorithm.recipe.nms.paper;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.craftbukkit.inventory.CraftSmithingTransformRecipe;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.recipe.nms.CachedBukkitRecipe;
import pers.yufiria.craftorithm.recipe.nms.NmsSmithingRecipe;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.Optional;
import org.jetbrains.annotations.Nullable;

public class SmithingTransformRecipe12109 extends SmithingTransformRecipe implements NmsSmithingRecipe<ItemStack> {

    private final NamespacedKey recipeKey;
    private final @Nullable RecipeChoice template, addition;
    private final @Nullable RecipeChoice base;
    private final TransmuteResult result;
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    SmithingTransformRecipe12109(NamespacedKey recipeKey, Optional<Ingredient> nmsTemplate, @Nullable RecipeChoice template, Ingredient nmsBase, RecipeChoice base, Optional<Ingredient> nmsAddition, @Nullable RecipeChoice addition, TransmuteResult transmuteresult) {
        super(nmsTemplate, nmsBase, nmsAddition, transmuteresult);
        this.recipeKey = recipeKey;
        this.template = template;
        this.addition = addition;
        this.base = base;
        this.result = transmuteresult;
    }

    @Override
    public NamespacedKey recipeKey() {
        return recipeKey;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public @Nullable RecipeChoice templateChoice() {
        return template;
    }

    @Override
    public @Nullable RecipeChoice baseChoice() {
        return base;
    }

    @Override
    public @Nullable RecipeChoice additionChoice() {
        return addition;
    }

    @Override
    public boolean isItemEmpty(ItemStack item) {
        return item.isEmpty();
    }

    @Override
    public org.bukkit.inventory.ItemStack mirrorItem(ItemStack item) {
        return CraftItemStack.asCraftMirror(item);
    }

    @Override
    public boolean matches(SmithingRecipeInput smithingInput, Level level) {
        return matchesNms(smithingInput.template(), smithingInput.base(), smithingInput.addition(), level.getWorld());
    }

    @Override
    public Recipe toBukkitRecipe(NamespacedKey id) {
        return cachedBukkitRecipe.get(() -> {
            net.minecraft.world.item.ItemStack nms = new ItemStack(result.item(), result.count(), result.components());
            org.bukkit.inventory.ItemStack result = CraftItemStack.asCraftMirror(nms);
            return new CraftSmithingTransformRecipe(id, result, template, base, addition);
        });
    }

    public static RecipeHolder<SmithingTransformRecipe> fromBukkit(NamespacedKey recipeKey, org.bukkit.inventory.SmithingTransformRecipe bukkitRecipe) {
        CraftSmithingTransformRecipe craftRecipe = CraftSmithingTransformRecipe.fromBukkitRecipe(bukkitRecipe);
        ItemStack nmsResult = CraftItemStack.asNMSCopy(bukkitRecipe.getResult());
        TransmuteResult transmuteResult = new TransmuteResult(nmsResult.getItemHolder(), nmsResult.getCount(), nmsResult.getComponentsPatch());
        return new RecipeHolder<>(CraftRecipe.toMinecraft(recipeKey), new SmithingTransformRecipe12109(recipeKey, craftRecipe.toNMSOptional(IngredientUtils.getBukkitChoice(bukkitRecipe.getTemplate()), false), bukkitRecipe.getTemplate(), craftRecipe.toNMS(IngredientUtils.getBukkitChoice(bukkitRecipe.getBase()), false), bukkitRecipe.getBase(), craftRecipe.toNMSOptional(IngredientUtils.getBukkitChoice(bukkitRecipe.getAddition()), false), bukkitRecipe.getAddition(), transmuteResult));
    }
}
