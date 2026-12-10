package pers.yufiria.craftorithm.recipe.nms;

import net.minecraft.world.IInventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeItemStack;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.level.World;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.v1_20_R1.inventory.CraftItemStack;
import org.bukkit.craftbukkit.v1_20_R1.inventory.CraftSmithingTransformRecipe;
import org.bukkit.craftbukkit.v1_20_R1.util.CraftNamespacedKey;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.util.IngredientUtils;

import org.jetbrains.annotations.Nullable;

public class SmithingTransformRecipe12001 extends SmithingTransformRecipe implements NmsSmithingRecipe<ItemStack> {

    private final NamespacedKey recipeKey;
    private final @Nullable RecipeChoice template, addition;
    private final @Nullable RecipeChoice base;
    private final ItemStack result;
    private final CachedBukkitRecipe cachedBukkitRecipe = new CachedBukkitRecipe();

    SmithingTransformRecipe12001(
        NamespacedKey recipeKey,
        RecipeItemStack nmsTemplate,
        RecipeChoice template,
        RecipeItemStack nmsBase,
        RecipeChoice base,
        RecipeItemStack nmsAddition,
        RecipeChoice addition,
        ItemStack result
    ) {
        super(CraftNamespacedKey.toMinecraft(recipeKey), nmsTemplate, nmsBase, nmsAddition, result);
        this.recipeKey = recipeKey;
        this.template = template;
        this.addition = addition;
        this.base = base;
        this.result = result;
    }

    @Override
    public NamespacedKey recipeKey() {
        return recipeKey;
    }

    @Override
    public boolean a(ItemStack itemstack) {
        return matchesSingleSlot(template, itemstack);
    }

    @Override
    public boolean b(ItemStack itemstack) {
        return matchesSingleSlot(base, itemstack);
    }

    @Override
    public boolean c(ItemStack itemstack) {
        return matchesSingleSlot(addition, itemstack);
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
        return item.b();
    }

    @Override
    public org.bukkit.inventory.ItemStack mirrorItem(ItemStack item) {
        return CraftItemStack.asCraftMirror(item);
    }

    @Override
    public boolean a(IInventory smithingInput, World world) {
        return matchesNms(smithingInput.a(0), smithingInput.a(1), smithingInput.a(2), world.getWorld());
    }

    @Override
    public Recipe toBukkitRecipe() {
        return cachedBukkitRecipe.get(() -> {
            org.bukkit.inventory.ItemStack result = CraftItemStack.asCraftMirror(this.result);
            return new CraftSmithingTransformRecipe(
                CraftNamespacedKey.fromMinecraft(this.e()),
                result,
                template, base, addition
            );
        });
    }

    public static SmithingTransformRecipe fromBukkit(NamespacedKey recipeKey, org.bukkit.inventory.SmithingTransformRecipe bukkitRecipe) {
        CraftSmithingTransformRecipe craftRecipe = CraftSmithingTransformRecipe.fromBukkitRecipe(bukkitRecipe);
        ItemStack nmsResult = CraftItemStack.asNMSCopy(bukkitRecipe.getResult());
        return new SmithingTransformRecipe12001(
            recipeKey,
            craftRecipe.toNMS(IngredientUtils.getBukkitChoice(bukkitRecipe.getTemplate()), true),
            bukkitRecipe.getTemplate(),
            craftRecipe.toNMS(IngredientUtils.getBukkitChoice(bukkitRecipe.getBase()), true),
            bukkitRecipe.getBase(),
            craftRecipe.toNMS(IngredientUtils.getBukkitChoice(bukkitRecipe.getAddition()), true),
            bukkitRecipe.getAddition(),
            nmsResult
        );
    }

}
