package pers.yufiria.craftorithm.recipe.nms;

import net.minecraft.core.Holder;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.level.World;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.v1_21_R5.inventory.CraftItemStack;
import org.bukkit.craftbukkit.v1_21_R5.inventory.CraftRecipe;
import org.bukkit.craftbukkit.v1_21_R5.inventory.CraftSmithingTrimRecipe;
import org.bukkit.craftbukkit.v1_21_R5.inventory.trim.CraftTrimPattern;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

public class SmithingTrimRecipe12106 extends SmithingTrimRecipe implements NmsSmithingRecipe<net.minecraft.world.item.ItemStack> {

    private final NamespacedKey recipeKey;
    private final @Nullable RecipeChoice template, addition;
    private final @Nullable RecipeChoice base;
    private final Holder<TrimPattern> trimPattern;
    private static final PlacementInfo EMPTY_PLACEMENT = PlacementInfo.a(List.of(Optional.empty()));
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    SmithingTrimRecipe12106(
        NamespacedKey recipeKey,
        RecipeItemStack nmsTemplate,
        RecipeChoice template,
        RecipeItemStack nmsBase,
        RecipeChoice base,
        RecipeItemStack nmsAddition,
        RecipeChoice addition,
        Holder<TrimPattern> trimPattern
    ) {
        super(nmsTemplate, nmsBase, nmsAddition, trimPattern);
        this.recipeKey = recipeKey;
        this.template = template;
        this.addition = addition;
        this.base = base;
        this.trimPattern = trimPattern;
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
        return cachedBukkitRecipe.get(() -> {
            Recipe recipe = new CraftSmithingTrimRecipe(id, template, base, addition, CraftTrimPattern.minecraftHolderToBukkit(this.trimPattern));
            return recipe;
        });
    }

    public static RecipeHolder<SmithingTrimRecipe> fromBukkit(NamespacedKey recipeKey, org.bukkit.inventory.SmithingTrimRecipe bukkitRecipe) {
        CraftSmithingTrimRecipe craftRecipe = CraftSmithingTrimRecipe.fromBukkitRecipe(bukkitRecipe);
        return new RecipeHolder<>(
            CraftRecipe.toMinecraft(recipeKey),
            new SmithingTrimRecipe12106(
                recipeKey,
                craftRecipe.toNMS(IngredientUtils.getBukkitChoice(craftRecipe.getTemplate()), false),
                bukkitRecipe.getTemplate(),
                craftRecipe.toNMS(IngredientUtils.getBukkitChoice(craftRecipe.getBase()), false),
                bukkitRecipe.getBase(),
                craftRecipe.toNMS(IngredientUtils.getBukkitChoice(craftRecipe.getAddition()), false),
                bukkitRecipe.getAddition(),
                CraftTrimPattern.bukkitToMinecraftHolder(bukkitRecipe.getTrimPattern())
            )
        );
    }

}
