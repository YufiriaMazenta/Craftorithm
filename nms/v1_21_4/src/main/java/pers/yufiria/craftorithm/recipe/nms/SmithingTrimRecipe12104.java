package pers.yufiria.craftorithm.recipe.nms;

import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.World;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.v1_21_R3.inventory.CraftItemStack;
import org.bukkit.craftbukkit.v1_21_R3.inventory.CraftRecipe;
import org.bukkit.craftbukkit.v1_21_R3.inventory.CraftSmithingTrimRecipe;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

public class SmithingTrimRecipe12104 extends SmithingTrimRecipe implements NmsSmithingRecipe<net.minecraft.world.item.ItemStack> {

    private final NamespacedKey recipeKey;
    private final @Nullable RecipeChoice template, addition;
    private final @Nullable RecipeChoice base;
    private static final PlacementInfo EMPTY_PLACEMENT = PlacementInfo.a(List.of(Optional.empty()));
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    SmithingTrimRecipe12104(NamespacedKey recipeKey, Optional<RecipeItemStack> nmsTemplate, @Nullable RecipeChoice template, Optional<RecipeItemStack> nmsBase, @Nullable RecipeChoice base, Optional<RecipeItemStack> nmsAddition, @Nullable RecipeChoice addition) {
        super(nmsTemplate, nmsBase, nmsAddition);
        this.recipeKey = recipeKey;
        this.template = template;
        this.addition = addition;
        this.base = base;
    }

    @Override
    public NamespacedKey recipeKey() {
        return recipeKey;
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
    public boolean isItemEmpty(net.minecraft.world.item.ItemStack item) {
        return item.f();
    }

    @Override
    public org.bukkit.inventory.ItemStack mirrorItem(net.minecraft.world.item.ItemStack item) {
        return CraftItemStack.asCraftMirror(item);
    }

    @Override
    public boolean a(SmithingRecipeInput smithingInput, World world) {
        return matchesNms(smithingInput.c(), smithingInput.d(), smithingInput.e(), world.getWorld());
    }

    @Override
    public PlacementInfo ao_() {
        return EMPTY_PLACEMENT;
    }

    @Override
    public Recipe toBukkitRecipe(NamespacedKey id) {
        return cachedBukkitRecipe.get(() -> new CraftSmithingTrimRecipe(id, template, base, addition));
    }

    public static RecipeHolder<SmithingTrimRecipe> fromBukkit(NamespacedKey recipeKey, org.bukkit.inventory.SmithingTrimRecipe bukkitRecipe) {
        CraftSmithingTrimRecipe craftRecipe = CraftSmithingTrimRecipe.fromBukkitRecipe(bukkitRecipe);
        return new RecipeHolder<>(CraftRecipe.toMinecraft(recipeKey), new SmithingTrimRecipe12104(
            recipeKey,
            craftRecipe.toNMSOptional(IngredientUtils.getBukkitChoice(bukkitRecipe.getTemplate()), false),
            bukkitRecipe.getTemplate(),
            craftRecipe.toNMSOptional(IngredientUtils.getBukkitChoice(bukkitRecipe.getBase()), false),
            bukkitRecipe.getBase(),
            craftRecipe.toNMSOptional(IngredientUtils.getBukkitChoice(bukkitRecipe.getAddition()), false),
            bukkitRecipe.getAddition()
        ));
    }
}
