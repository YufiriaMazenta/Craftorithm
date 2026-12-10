package pers.yufiria.craftorithm.recipe.nms.paper;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.level.Level;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.craftbukkit.inventory.CraftSmithingTrimRecipe;
import org.bukkit.craftbukkit.inventory.trim.CraftTrimPattern;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.recipe.nms.CachedBukkitRecipe;
import pers.yufiria.craftorithm.recipe.nms.NmsSmithingRecipe;
import pers.yufiria.craftorithm.util.IngredientUtils;

import org.jetbrains.annotations.Nullable;

public class SmithingTrimRecipe260300 extends SmithingTrimRecipe implements NmsSmithingRecipe<net.minecraft.world.item.ItemStack> {

    private final NamespacedKey recipeKey;
    private final @Nullable RecipeChoice template, addition;
    private final @Nullable RecipeChoice base;
    private final Holder<TrimPattern> trimPattern;
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    SmithingTrimRecipe260300(NamespacedKey recipeKey, Recipe.CommonInfo commonInfo, Ingredient nmsTemplate, RecipeChoice template, Ingredient nmsBase, RecipeChoice base, Ingredient nmsAddition, RecipeChoice addition, Holder<TrimPattern> trimPattern) {
        super(commonInfo, nmsTemplate, nmsBase, nmsAddition, trimPattern);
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
    public boolean isItemEmpty(net.minecraft.world.item.ItemStack item) {
        return item.isEmpty();
    }

    @Override
    public org.bukkit.inventory.ItemStack mirrorItem(net.minecraft.world.item.ItemStack item) {
        return CraftItemStack.asBukkitMirror(item);
    }

    @Override
    public boolean matches(SmithingRecipeInput smithingInput, Level level) {
        return matchesNms(smithingInput.template(), smithingInput.base(), smithingInput.addition(), level.getWorld());
    }

    @Override
    public org.bukkit.inventory.Recipe toBukkitRecipe(NamespacedKey id) {
        return cachedBukkitRecipe.get(() -> new CraftSmithingTrimRecipe(id, template, base, addition, CraftTrimPattern.minecraftHolderToBukkit(this.trimPattern)));
    }

    public static RecipeHolder<SmithingTrimRecipe> fromBukkit(NamespacedKey recipeKey, org.bukkit.inventory.SmithingTrimRecipe bukkitRecipe) {
        Recipe.CommonInfo commonInfo = new Recipe.CommonInfo(true);
        return new RecipeHolder<>(
            CraftNamespacedKey.toResourceKey(Registries.RECIPE, recipeKey),
            new SmithingTrimRecipe260300(
                recipeKey,
                commonInfo,
                CraftRecipe.toIngredient(IngredientUtils.getBukkitChoice(bukkitRecipe.getTemplate()), false),
                bukkitRecipe.getTemplate(),
                CraftRecipe.toIngredient(IngredientUtils.getBukkitChoice(bukkitRecipe.getBase()), false),
                bukkitRecipe.getBase(),
                CraftRecipe.toIngredient(IngredientUtils.getBukkitChoice(bukkitRecipe.getAddition()), false),
                bukkitRecipe.getAddition(),
                CraftTrimPattern.bukkitToMinecraftHolder(bukkitRecipe.getTrimPattern())
            )
        );
    }
}
