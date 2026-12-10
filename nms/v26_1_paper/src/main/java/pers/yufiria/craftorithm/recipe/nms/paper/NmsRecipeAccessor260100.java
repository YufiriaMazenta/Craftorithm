package pers.yufiria.craftorithm.recipe.nms.paper;

import crypticlib.CrypticLibBukkit;
import crypticlib.CrypticLibPlugin;
import crypticlib.MinecraftVersion;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.util.Lazy;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.craftbukkit.inventory.CraftStonecuttingRecipe;
import org.bukkit.craftbukkit.inventory.CraftTransmuteRecipe;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.jetbrains.annotations.Nullable;
import org.spigotmc.AsyncCatcher;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.nms.RecipeTableSession;
import pers.yufiria.craftorithm.recipe.nms.SessionBackedRecipeAccessor;
import pers.yufiria.craftorithm.recipe.sync.RecipeSyncManager;
import pers.yufiria.craftorithm.util.IngredientUtils;

@LifecycleTaskConfig(schedules = @LifecycleSchedule(phase = LifecyclePhase.LOAD))
public enum NmsRecipeAccessor260100 implements SessionBackedRecipeAccessor<RecipeHolder<?>, Object>, LifecycleTask {

    INSTANCE;

    //静态初始化不能触碰 NMS 类: 每个版本的 accessor 都会被注册进 COMPAT, 在不匹配的服务端上也会被类加载
    private static final Lazy<RecipeTableSession<RecipeHolder<?>>> RECIPE_TABLE = Lazy.of(() -> new RecipeTableSession<>(
        RecipeTableSession.Order.APPEND,
        RecipeHolder::id,
        () -> MinecraftServer.getServer().getRecipeManager().recipes.byType.values(),
        recipes -> MinecraftServer.getServer().getRecipeManager().recipes = RecipeMap.create(recipes)
    ));

    @Override
    public RecipeTableSession<RecipeHolder<?>> recipeTable() {
        return RECIPE_TABLE.get();
    }

    @Override
    public @Nullable RecipeHolder<?> toNmsRecipe(Recipe bukkitRecipe) {
        return toRecipeHolder(bukkitRecipe);
    }

    /**
     * 把 bukkit 配方转成服务端配方对象, 只做转换不写表; 处理不了的类型返回 null
     */
    static @Nullable RecipeHolder<?> toRecipeHolder(Recipe bukkitRecipe) {
        NamespacedKey recipeKey = RecipeManager.INSTANCE.getRecipeKey(bukkitRecipe);
        return switch (bukkitRecipe) {
            case ShapedRecipe shapedRecipe -> ShapedRecipe260100.fromBukkit(recipeKey, shapedRecipe);
            case ShapelessRecipe shapelessRecipe -> ShapelessRecipe260100.fromBukkit(recipeKey, shapelessRecipe);
            case FurnaceRecipe furnaceRecipe -> SmeltingRecipe260100.fromBukkit(recipeKey, furnaceRecipe);
            case SmokingRecipe smokingRecipe -> SmokingRecipe260100.fromBukkit(recipeKey, smokingRecipe);
            case CampfireRecipe campfireRecipe -> CampfireCookingRecipe260100.fromBukkit(recipeKey, campfireRecipe);
            case BlastingRecipe blastingRecipe -> BlastingRecipe260100.fromBukkit(recipeKey, blastingRecipe);
            case SmithingTransformRecipe smithingTransformRecipe -> SmithingTransformRecipe260100.fromBukkit(recipeKey, smithingTransformRecipe);
            case SmithingTrimRecipe smithingTrimRecipe -> SmithingTrimRecipe260100.fromBukkit(recipeKey, smithingTrimRecipe);
            case StonecuttingRecipe stonecuttingRecipe -> {
                CraftStonecuttingRecipe craftStonecuttingRecipe = CraftStonecuttingRecipe.fromBukkitRecipe(stonecuttingRecipe);
                yield new RecipeHolder<>(
                    CraftNamespacedKey.toResourceKey(Registries.RECIPE, recipeKey),
                    new StonecutterRecipe(
                        new net.minecraft.world.item.crafting.Recipe.CommonInfo(true),
                        CraftRecipe.toIngredient(IngredientUtils.getBukkitChoice(stonecuttingRecipe.getInputChoice()), true),
                        CraftItemStack.asTemplate(craftStonecuttingRecipe.getResult())
                    )
                );
            }
            case TransmuteRecipe transmuteRecipe -> {
                CraftTransmuteRecipe craftTransmuteRecipe = CraftTransmuteRecipe.fromBukkitRecipe(transmuteRecipe);
                yield new RecipeHolder<>(
                    CraftNamespacedKey.toResourceKey(Registries.RECIPE, recipeKey),
                    new net.minecraft.world.item.crafting.TransmuteRecipe(
                        new net.minecraft.world.item.crafting.Recipe.CommonInfo(true),
                        new CraftingRecipe.CraftingBookInfo(
                            CraftRecipe.getCategory(craftTransmuteRecipe.getCategory()),
                            craftTransmuteRecipe.getGroup()
                        ),
                        CraftRecipe.toIngredient(craftTransmuteRecipe.getInput(), true),
                        CraftRecipe.toIngredient(craftTransmuteRecipe.getMaterial(), true),
                        net.minecraft.world.item.crafting.TransmuteRecipe.DEFAULT_MATERIAL_COUNT,
                        CraftItemStack.asTemplate(craftTransmuteRecipe.getResult()),
                        false
                    )
                );
            }
            default -> null;
        };
    }

    @Override
    public Object toNmsKey(NamespacedKey recipeKey) {
        return CraftNamespacedKey.toResourceKey(Registries.RECIPE, recipeKey);
    }

    @Override
    public boolean tryRegisterCraftRecipe(Recipe bukkitRecipe) {
        if (bukkitRecipe instanceof CraftRecipe craftRecipe) {
            craftRecipe.addToRecipeManager();
            return true;
        }
        return false;
    }

    @Override
    public void checkMainThread(String opName) {
        AsyncCatcher.catchOp(opName);
    }

    @Override
    public void rebuildRecipes() {
        MinecraftServer server = MinecraftServer.getServer();
        server.getRecipeManager().finalizeRecipeLoading(server.getWorldData().enabledFeatures());
    }

    @Override
    public void buildRecipePacket() {
        MinecraftServer server = MinecraftServer.getServer();
        RecipeSyncManager.INSTANCE.setRecipePacket(new ClientboundUpdateRecipesPacket(
            server.getRecipeManager().getSynchronizedItemProperties(),
            server.getRecipeManager().getSynchronizedStonecutterRecipes()
        ));
    }

    @Override
    public boolean syncRecipes(Player player) {
        Object packet = RecipeSyncManager.INSTANCE.recipePacket();
        if (!(packet instanceof ClientboundUpdateRecipesPacket recipePacket) || !(player instanceof CraftPlayer craftPlayer)) {
            return false;
        }
        ServerPlayer serverPlayer = craftPlayer.getHandle();
        serverPlayer.connection.send(recipePacket);
        serverPlayer.getRecipeBook().sendInitialRecipeBook(serverPlayer);
        return true;
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifeCycle) {
        if (CrypticLibBukkit.isPaper()) {
            COMPAT.register(MinecraftVersion.V26_1.name(), () -> this);
        }
    }
}
