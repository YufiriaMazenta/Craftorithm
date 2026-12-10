package pers.yufiria.craftorithm.recipe.nms;

import crypticlib.CrypticLibPlugin;
import crypticlib.MinecraftVersion;
import crypticlib.lifecycle.LifecyclePhase;
import crypticlib.lifecycle.LifecycleSchedule;
import crypticlib.lifecycle.LifecycleTask;
import crypticlib.lifecycle.LifecycleTaskConfig;
import crypticlib.util.Lazy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.network.protocol.game.PacketPlayOutRecipeUpdate;
import net.minecraft.resources.MinecraftKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.EntityPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.v1_20_R3.entity.CraftPlayer;
import org.bukkit.craftbukkit.v1_20_R3.inventory.CraftRecipe;
import org.bukkit.craftbukkit.v1_20_R3.util.CraftNamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.jetbrains.annotations.Nullable;
import org.spigotmc.AsyncCatcher;
import pers.yufiria.craftorithm.recipe.RecipeManager;
import pers.yufiria.craftorithm.recipe.sync.RecipeSyncManager;

@LifecycleTaskConfig(schedules = @LifecycleSchedule(phase = LifecyclePhase.LOAD))
public enum NmsRecipeAccessor12003 implements SessionBackedRecipeAccessor<RecipeHolder<?>, MinecraftKey>, LifecycleTask {

    INSTANCE;

    //静态初始化不能触碰 NMS 类: 每个版本的 accessor 都会被注册进 COMPAT, 在不匹配的服务端上也会被类加载
    private static final Lazy<RecipeTableSession<RecipeHolder<?>>> RECIPE_TABLE = Lazy.of(() -> new RecipeTableSession<>(
        RecipeTableSession.Order.PREPEND,
        RecipeHolder::a,
        () -> {
            Collection<? extends Map<MinecraftKey, RecipeHolder<?>>> maps = MinecraftServer.getServer().aG().c.values();
            int total = 0;
            for (Map<MinecraftKey, RecipeHolder<?>> byId : maps) {
                total += byId.size();
            }
            List<RecipeHolder<?>> recipes = new ArrayList<>(total);
            for (Map<MinecraftKey, RecipeHolder<?>> byId : maps) {
                recipes.addAll(byId.values());
            }
            return recipes;
        },
        recipes -> MinecraftServer.getServer().aG().a(recipes)
    ));

    @Override
    public RecipeTableSession<RecipeHolder<?>> recipeTable() {
        return RECIPE_TABLE.get();
    }

    @Override
    public @Nullable RecipeHolder<?> toNmsRecipe(Recipe bukkitRecipe) {
        NamespacedKey recipeKey = RecipeManager.INSTANCE.getRecipeKey(bukkitRecipe);
        return switch (bukkitRecipe) {
            case ShapedRecipe shapedRecipe -> ShapedRecipe12003.fromBukkit(recipeKey, shapedRecipe);
            case ShapelessRecipe shapelessRecipe -> ShapelessRecipe12003.fromBukkit(recipeKey, shapelessRecipe);
            case FurnaceRecipe furnaceRecipe -> FurnaceRecipe12003.fromBukkit(recipeKey, furnaceRecipe);
            case SmokingRecipe smokingRecipe -> SmokingRecipe12003.fromBukkit(recipeKey, smokingRecipe);
            case CampfireRecipe campfireRecipe -> CampfireRecipe12003.fromBukkit(recipeKey, campfireRecipe);
            case BlastingRecipe blastingRecipe -> BlastingRecipe12003.fromBukkit(recipeKey, blastingRecipe);
            case SmithingTransformRecipe smithingTransformRecipe -> SmithingTransformRecipe12003.fromBukkit(recipeKey, smithingTransformRecipe);
            case SmithingTrimRecipe smithingTrimRecipe -> SmithingTrimRecipe12003.fromBukkit(recipeKey, smithingTrimRecipe);
            case StonecuttingRecipe stonecuttingRecipe -> StonecuttingRecipe12003.fromBukkit(recipeKey, stonecuttingRecipe);
            default -> null;
        };
    }

    @Override
    public MinecraftKey toNmsKey(NamespacedKey recipeKey) {
        return CraftNamespacedKey.toMinecraft(recipeKey);
    }

    @Override
    public boolean tryRegisterCraftRecipe(Recipe bukkitRecipe) {
        if (bukkitRecipe instanceof CraftRecipe craftRecipe) {
            craftRecipe.addToCraftingManager();
            return true;
        }
        return false;
    }

    @Override
    public void checkMainThread(String opName) {
        AsyncCatcher.catchOp(opName);
    }

    @Override
    public void buildRecipePacket() {
        MinecraftServer server = MinecraftServer.getServer();
        RecipeSyncManager.INSTANCE.setRecipePacket(new PacketPlayOutRecipeUpdate(server.aG().b()));
    }

    @Override
    public boolean syncRecipes(Player player) {
        Object packet = RecipeSyncManager.INSTANCE.recipePacket();
        if (!(packet instanceof PacketPlayOutRecipeUpdate recipePacket) || !(player instanceof CraftPlayer craftPlayer)) {
            return false;
        }
        EntityPlayer entityPlayer = craftPlayer.getHandle();
        entityPlayer.c.b(recipePacket);
        entityPlayer.I().a(entityPlayer);
        return true;
    }

    @Override
    public void onLifecycle(CrypticLibPlugin plugin, LifecyclePhase lifeCycle) {
        COMPAT.register(MinecraftVersion.V1_20_3.name(), () -> this);
    }
}
