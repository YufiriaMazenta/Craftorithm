package pers.yufiria.craftorithm.recipe.ingredient;

import crypticlib.util.MaterialHelper;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import pers.yufiria.craftorithm.item.*;
import pers.yufiria.craftorithm.recipe.exception.RecipeLoadException;
import pers.yufiria.craftorithm.util.IngredientUtils;

import java.util.Locale;
import java.util.Optional;

@SuppressWarnings("removal")
public enum ItemIdRecipeChoiceParser implements RecipeChoiceParser {

    INSTANCE;

    @Override
    public RecipeChoice parse(String choiceStr) {
        if (choiceStr == null || choiceStr.isEmpty()) {
            throw new RecipeLoadException(choiceStr + " is not a valid ingredient ID.");
        }
        int colonIndex = choiceStr.indexOf(':');
        if (colonIndex == -1) {
            Material material = Material.matchMaterial(choiceStr);
            if (material == null) {
                throw new RecipeLoadException(choiceStr + " is not a valid material");
            }
            return new ItemIdRecipeChoice(
                new RecipeChoice.MaterialChoice(material),
                null,
                CompiledItemIdMatcher.ofSingle(NamespacedItemId.fromMaterial(material))
            );
        }

        String namespace = choiceStr.substring(0, colonIndex).toLowerCase(Locale.ROOT);
        switch (namespace) {
            case "minecraft" -> {
                Material material = MaterialHelper.matchMaterial(choiceStr);
                if (material == null) {
                    throw new RecipeLoadException(choiceStr + " is not a valid material");
                }
                return new ItemIdRecipeChoice(
                    new RecipeChoice.MaterialChoice(material),
                    null,
                    CompiledItemIdMatcher.ofSingle(NamespacedItemId.fromMaterial(material))
                );
            }
            case ItemGroup.GROUP_TYPE_TAG -> {
                String tagKeyStr = choiceStr.substring(colonIndex + 1);
                Optional<Tag<Material>> tagOpt = IngredientUtils.getTag(tagKeyStr);
                if (tagOpt.isEmpty()) {
                    throw new RecipeLoadException(tagKeyStr + " is not a valid tag");
                }
                Tag<Material> materialTag = tagOpt.get();
                return new ItemIdRecipeChoice(
                    new RecipeChoice.MaterialChoice(materialTag),
                    choiceStr.startsWith(ItemGroup.GROUP_TYPE_TAG + ":") ? choiceStr : null,
                    CompiledItemIdMatcher.ofMaterials(materialTag.getValues())
                );
            }
            case ItemGroup.GROUP_TYPE_ITEM_PACK -> {
                String packId = choiceStr.substring(colonIndex + 1);
                ItemPack itemPack = ItemManager.INSTANCE.getItemPack(packId);
                if (itemPack == null) {
                    throw new RecipeLoadException(packId + " is not a valid item pack");
                }
                RecipeChoice bukkitChoice = BukkitRecipeChoiceParser.toItemPackChoice(itemPack);
                return new ItemIdRecipeChoice(
                    bukkitChoice,
                    choiceStr.startsWith(ItemGroup.GROUP_TYPE_ITEM_PACK + ":") ? choiceStr : null,
                    CompiledItemIdMatcher.ofItemIds(itemPack.itemIds())
                );
            }
            default -> {
                NamespacedItemIdStack idStack = NamespacedItemIdStack.fromString(choiceStr);
                ItemStack item = ItemManager.INSTANCE.matchItem(idStack)
                    .orElseThrow(() -> new RecipeLoadException("Cannot parse item by choice name: " + choiceStr))
                    .clone();
                item.setAmount(1);
                RecipeChoice bukkitChoice = new RecipeChoice.ExactChoice(item);
                NamespacedItemId resolvedId = resolveCanonicalId(item, idStack.itemId());
                return new ItemIdRecipeChoice(bukkitChoice, null, CompiledItemIdMatcher.ofSingle(resolvedId));
            }
        }
    }

    /**
     * 直接将配置字符串编译为 {@link CompiledItemIdMatcher}，不构造无用的 Bukkit {@link RecipeChoice}（如 remainders 场景）
     */
    public CompiledItemIdMatcher parseMatcher(String choiceStr) {
        if (choiceStr == null || choiceStr.isEmpty()) {
            throw new RecipeLoadException(choiceStr + " is not a valid ingredient ID.");
        }
        int colonIndex = choiceStr.indexOf(':');
        if (colonIndex == -1) {
            Material material = Material.matchMaterial(choiceStr);
            if (material == null) {
                throw new RecipeLoadException(choiceStr + " is not a valid material");
            }
            return CompiledItemIdMatcher.ofSingle(NamespacedItemId.fromMaterial(material));
        }

        String namespace = choiceStr.substring(0, colonIndex).toLowerCase(Locale.ROOT);
        return switch (namespace) {
            case "minecraft" -> {
                Material material = MaterialHelper.matchMaterial(choiceStr);
                if (material == null) {
                    throw new RecipeLoadException(choiceStr + " is not a valid material");
                }
                yield CompiledItemIdMatcher.ofSingle(NamespacedItemId.fromMaterial(material));
            }
            case ItemGroup.GROUP_TYPE_TAG -> {
                String tagKeyStr = choiceStr.substring(colonIndex + 1);
                Tag<Material> materialTag = IngredientUtils.getTag(tagKeyStr)
                    .orElseThrow(() -> new RecipeLoadException(tagKeyStr + " is not a valid tag"));
                yield CompiledItemIdMatcher.ofMaterials(materialTag.getValues());
            }
            case ItemGroup.GROUP_TYPE_ITEM_PACK -> {
                String packId = choiceStr.substring(colonIndex + 1);
                ItemPack itemPack = ItemManager.INSTANCE.getItemPack(packId);
                if (itemPack == null) {
                    throw new RecipeLoadException(packId + " is not a valid item pack");
                }
                yield CompiledItemIdMatcher.ofItemIds(itemPack.itemIds());
            }
            default -> {
                NamespacedItemIdStack idStack = NamespacedItemIdStack.fromString(choiceStr);
                ItemStack item = ItemManager.INSTANCE.matchItem(idStack)
                    .orElseThrow(() -> new RecipeLoadException("Cannot parse item by choice name: " + choiceStr));
                yield CompiledItemIdMatcher.ofSingle(resolveCanonicalId(item, idStack.itemId()));
            }
        };
    }

    private static NamespacedItemId resolveCanonicalId(ItemStack item, NamespacedItemId fallbackId) {
        ItemProvider provider = ItemManager.INSTANCE.itemProviders().get(fallbackId.namespace());
        if (provider != null) {
            try {
                NamespacedItemId canonical = provider.matchItemId(item);
                if (canonical != null) {
                    return canonical;
                }
            } catch (Throwable t) {
                provider.logError(t);
            }
        }
        return fallbackId;
    }

}
