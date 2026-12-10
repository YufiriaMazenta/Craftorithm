package pers.yufiria.craftorithm.recipe.nms;

import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.item.ItemManager;
import pers.yufiria.craftorithm.recipe.worldcondition.WorldConditionHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * 有序配方的通用实现：包含形状、材料、位掩码与快速匹配逻辑
 * <p>
 * 内部使用扁平数组和占槽位掩码，匹配时在维度/数量/世界条件/占槽形状完全通过之前不分配镜像对象
 */
public class CustomShapedRecipePattern {

    protected final int width;
    protected final int height;
    protected final int ingredientCount;
    protected final List<Optional<RecipeChoice>> ingredients;
    protected final boolean symmetrical;

    private final @Nullable RecipeChoice[] choices;
    private final @Nullable RecipeChoice[] mirroredChoices;
    private final boolean hasBitmask;
    private final int occupiedMask;
    private final int mirroredOccupiedMask;
    private final int firstOccupiedIndex;

    public CustomShapedRecipePattern(int width, int height, List<Optional<RecipeChoice>> ingredients) {
        this(width, height, toChoiceArray(ingredients), ingredients);
    }

    private CustomShapedRecipePattern(
        int width,
        int height,
        @Nullable RecipeChoice[] choices,
        @Nullable List<Optional<RecipeChoice>> existingOptionals
    ) {
        this.width = width;
        this.height = height;
        this.choices = choices;
        int size = choices.length;
        int count = 0;
        int firstIdx = -1;
        boolean useBitmask = size <= 32;
        int mask = 0;
        for (int i = 0; i < size; i++) {
            if (choices[i] != null) {
                count++;
                if (firstIdx < 0) {
                    firstIdx = i;
                }
                if (useBitmask) {
                    mask |= (1 << i);
                }
            }
        }
        this.ingredientCount = count;
        this.firstOccupiedIndex = firstIdx;
        this.hasBitmask = useBitmask;
        this.occupiedMask = mask;
        this.symmetrical = computeSymmetrical(width, height, choices);

        if (this.symmetrical) {
            this.mirroredChoices = choices;
            this.mirroredOccupiedMask = mask;
        } else {
            RecipeChoice[] mirrored = new RecipeChoice[size];
            int mMask = 0;
            for (int row = 0; row < height; row++) {
                int rowOffset = row * width;
                for (int col = 0; col < width; col++) {
                    RecipeChoice c = choices[(width - 1 - col) + rowOffset];
                    int dst = col + rowOffset;
                    mirrored[dst] = c;
                    if (useBitmask && c != null) {
                        mMask |= (1 << dst);
                    }
                }
            }
            this.mirroredChoices = mirrored;
            this.mirroredOccupiedMask = mMask;
        }

        if (existingOptionals != null) {
            this.ingredients = existingOptionals;
        } else {
            List<Optional<RecipeChoice>> optList = new ArrayList<>(size);
            for (RecipeChoice c : choices) {
                optList.add(Optional.ofNullable(c));
            }
            this.ingredients = optList;
        }
    }

    private static @Nullable RecipeChoice[] toChoiceArray(List<Optional<RecipeChoice>> ingredients) {
        RecipeChoice[] arr = new RecipeChoice[ingredients.size()];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = ingredients.get(i).orElse(null);
        }
        return arr;
    }

    /**
     * 解析 Bukkit 有序配方的形状与材料
     */
    public static CustomShapedRecipePattern fromBukkitRecipe(ShapedRecipe shapedRecipe) {
        return fromShapeAndChoices(shapedRecipe.getShape(), shapedRecipe.getChoiceMap());
    }

    /**
     * 直接从已获取的 shape 与 choiceMap 构建，避免重复调用 {@link ShapedRecipe#getChoiceMap()} 触发克隆
     */
    public static CustomShapedRecipePattern fromShapeAndChoices(String[] shape, Map<Character, RecipeChoice> choiceMap) {
        int height = shape.length;
        int width = 0;
        for (String line : shape) {
            if (line.length() > width) {
                width = line.length();
            }
        }
        RecipeChoice[] choices = new RecipeChoice[width * height];
        for (int row = 0; row < height; row++) {
            String line = shape[row];
            int lineLen = line.length();
            int rowOffset = row * width;
            for (int col = 0; col < width; col++) {
                if (col < lineLen) {
                    char key = line.charAt(col);
                    if (key != ' ') {
                        choices[rowOffset + col] = choiceMap.get(key);
                    }
                }
            }
        }
        return new CustomShapedRecipePattern(width, height, choices, null);
    }

    private static boolean computeSymmetrical(int width, int height, @Nullable RecipeChoice[] choices) {
        if (width <= 1) {
            return true;
        }
        int half = width / 2;
        for (int row = 0; row < height; row++) {
            int rowOffset = row * width;
            for (int col = 0; col < half; col++) {
                if (!Objects.equals(choices[rowOffset + col], choices[rowOffset + (width - 1 - col)])) {
                    return false;
                }
            }
        }
        return true;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int ingredientCount() {
        return ingredientCount;
    }

    public List<Optional<RecipeChoice>> ingredients() {
        return ingredients;
    }

    public boolean symmetrical() {
        return symmetrical;
    }

    public boolean matchesDimensions(int inputWidth, int inputHeight, int inputIngredientCount) {
        return inputIngredientCount == ingredientCount && inputWidth == width && inputHeight == height;
    }

    /**
     * 1.21+ 零分配快速匹配路径（直接作用于 NMS CraftingInput，惰性镜像，canCraft 后置）
     */
    public <I> boolean matchesSince1_21(I input, World world, NamespacedKey recipeKey, NmsCraftingRecipe<I> adapter) {
        if (adapter.inputIngredientCount(input) != ingredientCount
            || adapter.inputWidth(input) != width
            || adapter.inputHeight(input) != height) {
            return false;
        }
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey, world)) {
            return false;
        }
        int size = choices.length;
        if (ingredientCount == 0) {
            return true;
        }

        if (hasBitmask) {
            int inputMask = 0;
            for (int i = 0; i < size; i++) {
                if (!adapter.isInputSlotEmpty(input, i)) {
                    inputMask |= (1 << i);
                }
            }
            boolean tryNormal = (inputMask == occupiedMask);
            boolean tryMirrored = !symmetrical && (inputMask == mirroredOccupiedMask);
            if (!tryNormal && !tryMirrored) {
                return false;
            }
            // 1x1 / 单材料快路径：无需分配 ItemStack[] 缓存
            if (ingredientCount == 1 && tryNormal) {
                ItemStack single = adapter.mirrorInputSlot(input, firstOccupiedIndex);
                return choices[firstOccupiedIndex].test(single)
                    && ItemManager.INSTANCE.canCraft(new ItemStack[]{single}, recipeKey);
            }
            ItemStack[] mirrors = new ItemStack[size];
            if (tryNormal && testMaskedSince1_21(input, adapter, choices, mirrors)) {
                return ItemManager.INSTANCE.canCraft(mirrors, recipeKey);
            }
            if (tryMirrored && testMaskedSince1_21(input, adapter, mirroredChoices, mirrors)) {
                return ItemManager.INSTANCE.canCraft(mirrors, recipeKey);
            }
            return false;
        }

        // >32 槽位回退路径
        ItemStack[] mirrors = new ItemStack[size];
        if (!symmetrical && testUnmaskedSince1_21(input, adapter, mirroredChoices, mirrors)) {
            return ItemManager.INSTANCE.canCraft(mirrors, recipeKey);
        }
        if (testUnmaskedSince1_21(input, adapter, choices, mirrors)) {
            return ItemManager.INSTANCE.canCraft(mirrors, recipeKey);
        }
        return false;
    }

    private <I> boolean testMaskedSince1_21(
        I input,
        NmsCraftingRecipe<I> adapter,
        @Nullable RecipeChoice[] patternChoices,
        ItemStack[] mirrors
    ) {
        for (int i = 0; i < patternChoices.length; i++) {
            RecipeChoice choice = patternChoices[i];
            if (choice == null) {
                continue;
            }
            ItemStack mirror = mirrors[i];
            if (mirror == null) {
                mirror = adapter.mirrorInputSlot(input, i);
                mirrors[i] = mirror;
            }
            if (!choice.test(mirror)) {
                return false;
            }
        }
        return true;
    }

    private <I> boolean testUnmaskedSince1_21(
        I input,
        NmsCraftingRecipe<I> adapter,
        @Nullable RecipeChoice[] patternChoices,
        ItemStack[] mirrors
    ) {
        for (int i = 0; i < patternChoices.length; i++) {
            RecipeChoice choice = patternChoices[i];
            if (choice == null) {
                if (!adapter.isInputSlotEmpty(input, i)) {
                    return false;
                }
                continue;
            }
            if (adapter.isInputSlotEmpty(input, i)) {
                return false;
            }
            ItemStack mirror = mirrors[i];
            if (mirror == null) {
                mirror = adapter.mirrorInputSlot(input, i);
                mirrors[i] = mirror;
            }
            if (!choice.test(mirror)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 1.20 ~ 1.20.5 零分配快速匹配路径（直接作用于 NMS InventoryCrafting，先统计非空数量与位掩码再惰性镜像）
     */
    public <I> boolean matchesBefore1_21(I input, World world, NamespacedKey recipeKey, NmsCraftingRecipe<I> adapter) {
        int inputWidth = adapter.inputWidth(input);
        int inputHeight = adapter.inputHeight(input);
        if (inputWidth < width || inputHeight < height) {
            return false;
        }
        int inputSize = inputWidth * inputHeight;
        boolean useBitmask = inputSize <= 32;
        int count = 0;
        int inputMask = 0;
        for (int i = 0; i < inputSize; i++) {
            if (!adapter.isInputSlotEmpty(input, i)) {
                count++;
                if (useBitmask) {
                    inputMask |= (1 << i);
                }
            }
        }
        if (count != ingredientCount) {
            return false;
        }
        if (!WorldConditionHandler.INSTANCE.canRecipeUse(recipeKey, world)) {
            return false;
        }
        if (ingredientCount == 0) {
            return true;
        }

        ItemStack[] mirrors = null;
        int maxOffsetX = inputWidth - width;
        int maxOffsetY = inputHeight - height;
        for (int offsetY = 0; offsetY <= maxOffsetY; offsetY++) {
            for (int offsetX = 0; offsetX <= maxOffsetX; offsetX++) {
                if (useBitmask) {
                    if (shiftedMask(choices, inputWidth, offsetX, offsetY) == inputMask) {
                        if (mirrors == null) {
                            mirrors = new ItemStack[inputSize];
                        }
                        if (testMaskedBefore1_21(input, adapter, choices, inputWidth, offsetX, offsetY, mirrors)) {
                            return ItemManager.INSTANCE.canCraft(mirrors, recipeKey);
                        }
                    }
                    if (!symmetrical && shiftedMask(mirroredChoices, inputWidth, offsetX, offsetY) == inputMask) {
                        if (mirrors == null) {
                            mirrors = new ItemStack[inputSize];
                        }
                        if (testMaskedBefore1_21(input, adapter, mirroredChoices, inputWidth, offsetX, offsetY, mirrors)) {
                            return ItemManager.INSTANCE.canCraft(mirrors, recipeKey);
                        }
                    }
                } else {
                    if (mirrors == null) {
                        mirrors = new ItemStack[inputSize];
                    }
                    if (testUnmaskedBefore1_21(input, adapter, choices, inputWidth, inputHeight, offsetX, offsetY, mirrors)) {
                        return ItemManager.INSTANCE.canCraft(mirrors, recipeKey);
                    }
                    if (!symmetrical && testUnmaskedBefore1_21(input, adapter, mirroredChoices, inputWidth, inputHeight, offsetX, offsetY, mirrors)) {
                        return ItemManager.INSTANCE.canCraft(mirrors, recipeKey);
                    }
                }
            }
        }
        return false;
    }

    private int shiftedMask(@Nullable RecipeChoice[] patternChoices, int inputWidth, int offsetX, int offsetY) {
        int mask = 0;
        for (int row = 0; row < height; row++) {
            int pRowOffset = row * width;
            int gRowOffset = (row + offsetY) * inputWidth + offsetX;
            for (int col = 0; col < width; col++) {
                if (patternChoices[pRowOffset + col] != null) {
                    mask |= (1 << (gRowOffset + col));
                }
            }
        }
        return mask;
    }

    private <I> boolean testMaskedBefore1_21(
        I input,
        NmsCraftingRecipe<I> adapter,
        @Nullable RecipeChoice[] patternChoices,
        int inputWidth,
        int offsetX,
        int offsetY,
        ItemStack[] mirrors
    ) {
        for (int row = 0; row < height; row++) {
            int pRowOffset = row * width;
            int gRowOffset = (row + offsetY) * inputWidth + offsetX;
            for (int col = 0; col < width; col++) {
                RecipeChoice choice = patternChoices[pRowOffset + col];
                if (choice == null) {
                    continue;
                }
                int slot = gRowOffset + col;
                ItemStack mirror = mirrors[slot];
                if (mirror == null) {
                    mirror = adapter.mirrorInputSlot(input, slot);
                    mirrors[slot] = mirror;
                }
                if (!choice.test(mirror)) {
                    return false;
                }
            }
        }
        return true;
    }

    private <I> boolean testUnmaskedBefore1_21(
        I input,
        NmsCraftingRecipe<I> adapter,
        @Nullable RecipeChoice[] patternChoices,
        int inputWidth,
        int inputHeight,
        int offsetX,
        int offsetY,
        ItemStack[] mirrors
    ) {
        for (int row = 0; row < inputHeight; row++) {
            int pRow = row - offsetY;
            int gRowOffset = row * inputWidth;
            for (int col = 0; col < inputWidth; col++) {
                int pCol = col - offsetX;
                RecipeChoice choice = (pCol >= 0 && pRow >= 0 && pCol < width && pRow < height)
                    ? patternChoices[pRow * width + pCol]
                    : null;
                int slot = gRowOffset + col;
                if (choice == null) {
                    if (!adapter.isInputSlotEmpty(input, slot)) {
                        return false;
                    }
                    continue;
                }
                if (adapter.isInputSlotEmpty(input, slot)) {
                    return false;
                }
                ItemStack mirror = mirrors[slot];
                if (mirror == null) {
                    mirror = adapter.mirrorInputSlot(input, slot);
                    mirrors[slot] = mirror;
                }
                if (!choice.test(mirror)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * 1.20 ~ 1.20.5 的 Bukkit 列表匹配方式
     */
    public boolean matchesBefore1_21(List<ItemStack> inputItems, int inputWidth, int inputHeight) {
        if (inputWidth < width || inputHeight < height) {
            return false;
        }
        for (int offsetY = 0; offsetY <= inputHeight - height; offsetY++) {
            for (int offsetX = 0; offsetX <= inputWidth - width; offsetX++) {
                if (matchesBefore1_21List(inputItems, inputWidth, inputHeight, offsetX, offsetY, choices)) {
                    return true;
                }
                if (!symmetrical && matchesBefore1_21List(inputItems, inputWidth, inputHeight, offsetX, offsetY, mirroredChoices)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 1.21 起的 Bukkit 列表匹配方式
     */
    public boolean matchesSince1_21(List<ItemStack> inputItems, int inputWidth, int inputHeight, int inputIngredientCount) {
        if (!matchesDimensions(inputWidth, inputHeight, inputIngredientCount)) {
            return false;
        }
        if (!symmetrical && matchesSince1_21List(inputItems, mirroredChoices)) {
            return true;
        }
        return matchesSince1_21List(inputItems, choices);
    }

    private boolean matchesBefore1_21List(
        List<ItemStack> inputItems,
        int inputWidth,
        int inputHeight,
        int offsetX,
        int offsetY,
        @Nullable RecipeChoice[] patternChoices
    ) {
        for (int row = 0; row < inputHeight; row++) {
            int pRow = row - offsetY;
            int gRowOffset = row * inputWidth;
            for (int col = 0; col < inputWidth; col++) {
                int pCol = col - offsetX;
                RecipeChoice choice = (pCol >= 0 && pRow >= 0 && pCol < width && pRow < height)
                    ? patternChoices[pRow * width + pCol]
                    : null;
                if (!NmsRecipeMatchUtils.testChoice(choice, inputItems.get(gRowOffset + col))) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean matchesSince1_21List(List<ItemStack> inputItems, @Nullable RecipeChoice[] patternChoices) {
        for (int i = 0; i < patternChoices.length; i++) {
            if (!NmsRecipeMatchUtils.testChoice(patternChoices[i], inputItems.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * 按宽高生成还原 Bukkit 配方时使用的 shape，材料字符从 a 开始按行优先排列
     *
     * @return 宽或高超出 3 时返回 null
     */
    public String[] shapeArray() {
        if (width < 1 || width > 3 || height < 1 || height > 3) {
            return null;
        }
        String[] shape = new String[height];
        char[] line = new char[width];
        for (int row = 0; row < height; row++) {
            int rowOffset = row * width;
            for (int column = 0; column < width; column++) {
                line[column] = (char) ('a' + rowOffset + column);
            }
            shape[row] = new String(line);
        }
        return shape;
    }

    /**
     * 按 shape 中的字符顺序把材料设置到 Bukkit 配方上，空位跳过
     */
    public void applyIngredients(BiConsumer<Character, RecipeChoice> ingredientSetter) {
        char ingredientKey = 'a';
        for (RecipeChoice choice : choices) {
            if (choice != null) {
                ingredientSetter.accept(ingredientKey, choice);
            }
            ingredientKey++;
        }
    }

    /**
     * 把 shape 中未定义材料的字符替换为空格，避免按缺失的字符去取材料
     */
    public static String[] replaceUndefinedIngredients(String[] shape, Map<Character, RecipeChoice> choiceMap) {
        String[] filteredShape = new String[shape.length];
        for (int row = 0; row < shape.length; row++) {
            String line = shape[row];
            int len = line.length();
            char[] filtered = new char[len];
            for (int i = 0; i < len; i++) {
                char ingredientKey = line.charAt(i);
                filtered[i] = choiceMap.get(ingredientKey) == null ? ' ' : ingredientKey;
            }
            filteredShape[row] = new String(filtered);
        }
        return filteredShape;
    }

}
