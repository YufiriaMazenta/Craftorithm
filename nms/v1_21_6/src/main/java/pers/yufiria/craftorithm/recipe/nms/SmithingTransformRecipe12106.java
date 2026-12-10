package pers.yufiria.craftorithm.recipe.nms;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.World;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.v1_21_R5.inventory.CraftItemStack;
import org.bukkit.craftbukkit.v1_21_R5.inventory.CraftRecipe;
import org.bukkit.craftbukkit.v1_21_R5.inventory.CraftSmithingTransformRecipe;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

public class SmithingTransformRecipe12106 extends SmithingTransformRecipe implements NmsSmithingRecipe<ItemStack> {

    private final NamespacedKey recipeKey;
    private final @Nullable RecipeChoice template, addition;
    private final @Nullable RecipeChoice base;
    private final TransmuteResult result;
    private static final PlacementInfo EMPTY_PLACEMENT = PlacementInfo.a(List.of(Optional.empty()));
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    SmithingTransformRecipe12106(
        NamespacedKey recipeKey,
        Optional<RecipeItemStack> nmsTemplate,
        @Nullable RecipeChoice template,
        RecipeItemStack nmsBase,
        RecipeChoice base,
        Optional<RecipeItemStack> nmsAddition,
        @Nullable RecipeChoice addition,
        TransmuteResult transmuteresult
    ) {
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
    public PlacementInfo ao_() {
        return EMPTY_PLACEMENT;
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
        return item.f();
    }

    @Override
    public org.bukkit.inventory.ItemStack mirrorItem(ItemStack item) {
        return CraftItemStack.asCraftMirror(item);
    }

    @Override
    public boolean a(SmithingRecipeInput smithingInput, World world) {
        return matchesNms(smithingInput.c(), smithingInput.d(), smithingInput.e(), world.getWorld());
    }

    @Override
    public Recipe toBukkitRecipe(NamespacedKey id) {
        return cachedBukkitRecipe.get(() -> {
            net.minecraft.world.item.ItemStack nms = new net.minecraft.world.item.ItemStack(result.b(), result.c(), result.d());
            org.bukkit.inventory.ItemStack result = CraftItemStack.asCraftMirror(nms);
            return new CraftSmithingTransformRecipe(id, result, template, base, addition);
        });
    }

    public static RecipeHolder<SmithingTransformRecipe> fromBukkit(NamespacedKey recipeKey, org.bukkit.inventory.SmithingTransformRecipe bukkitRecipe) {
        CraftSmithingTransformRecipe craftRecipe = CraftSmithingTransformRecipe.fromBukkitRecipe(bukkitRecipe);
        ItemStack nmsResult = CraftItemStack.asNMSCopy(bukkitRecipe.getResult());
        TransmuteResult transmuteResult = new TransmuteResult(
            nmsResult.i(),
            nmsResult.M(),
            nmsResult.d()
        );
        return new RecipeHolder<>(
            CraftRecipe.toMinecraft(recipeKey),
            new SmithingTransformRecipe12106(
                recipeKey,
                craftRecipe.toNMSOptional(IngredientUtils.getBukkitChoice(bukkitRecipe.getTemplate()), false),
                bukkitRecipe.getTemplate(),
                craftRecipe.toNMS(IngredientUtils.getBukkitChoice(bukkitRecipe.getBase()), false),
                bukkitRecipe.getBase(),
                craftRecipe.toNMSOptional(IngredientUtils.getBukkitChoice(bukkitRecipe.getAddition()), false),
                bukkitRecipe.getAddition(),
                transmuteResult
            )
        );
    }

}
