package pers.yufiria.craftorithm.recipe.nms;

import crypticlib.util.ItemHelper;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * 有序配方的通用实现：包含形状、材料与占槽位掩码
 * <p>
 * 匹配时先比较维度、非空数量与占槽位掩码，全部通过后才逐格测试材料。
 * 掩码用单个 int 表示，合成格最大 3×3，不会超出 31 个槽位。
 */
public class CustomShapedRecipePattern {

    protected final int width;
    protected final int height;
    protected final int ingredientCount;
    protected final List<Optional<RecipeChoice>> ingredients;
    protected final boolean symmetrical;

    private final @Nullable RecipeChoice[] choices;
    private final @Nullable RecipeChoice[] mirroredChoices;
    private final int occupiedMask;
    private final int mirroredOccupiedMask;

    public CustomShapedRecipePattern(int width, int height, List<Optional<RecipeChoice>> ingredients) {
        this.width = width;
        this.height = height;
        this.ingredients = ingredients;
        this.choices = toChoiceArray(ingredients);
        int size = choices.length;
        int count = 0;
        int mask = 0;
        for (int i = 0; i < size; i++) {
            if (choices[i] != null) {
                count++;
                mask |= (1 << i);
            }
        }
        this.ingredientCount = count;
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
                    if (c != null) {
                        mMask |= (1 << dst);
                    }
                }
            }
            this.mirroredChoices = mirrored;
            this.mirroredOccupiedMask = mMask;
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
        ShapedRecipeShape shape = ShapedRecipeShape.of(shapedRecipe);
        return new CustomShapedRecipePattern(shape.width(), shape.height(), shape.ingredients());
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
     * 1.20 ~ 1.20.5 的 Bukkit 列表匹配方式：先统计非空数量与占槽掩码，再在合成格内滑动寻找匹配位置
     */
    public boolean matchesBefore1_21(List<ItemStack> inputItems, int inputWidth, int inputHeight) {
        if (inputWidth < width || inputHeight < height) {
            return false;
        }
        int inputSize = inputWidth * inputHeight;
        int count = 0;
        int inputMask = 0;
        for (int i = 0; i < inputSize; i++) {
            if (!ItemHelper.isAir(inputItems.get(i))) {
                count++;
                inputMask |= (1 << i);
            }
        }
        if (count != ingredientCount) {
            return false;
        }
        if (ingredientCount == 0) {
            return true;
        }
        for (int offsetY = 0; offsetY <= inputHeight - height; offsetY++) {
            for (int offsetX = 0; offsetX <= inputWidth - width; offsetX++) {
                if (shiftedMask(choices, inputWidth, offsetX, offsetY) == inputMask
                    && matchesBefore1_21List(inputItems, inputWidth, inputHeight, offsetX, offsetY, choices)) {
                    return true;
                }
                if (!symmetrical
                    && shiftedMask(mirroredChoices, inputWidth, offsetX, offsetY) == inputMask
                    && matchesBefore1_21List(inputItems, inputWidth, inputHeight, offsetX, offsetY, mirroredChoices)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 1.21 起的 Bukkit 列表匹配方式：维度与非空数量一致后比较占槽掩码，掩码不匹配时直接结束
     */
    public boolean matchesSince1_21(List<ItemStack> inputItems, int inputWidth, int inputHeight, int inputIngredientCount) {
        if (!matchesDimensions(inputWidth, inputHeight, inputIngredientCount)) {
            return false;
        }
        if (ingredientCount == 0) {
            return true;
        }
        int inputMask = 0;
        for (int i = 0; i < choices.length; i++) {
            if (!ItemHelper.isAir(inputItems.get(i))) {
                inputMask |= (1 << i);
            }
        }
        boolean tryNormal = (inputMask == occupiedMask);
        boolean tryMirrored = !symmetrical && (inputMask == mirroredOccupiedMask);
        if (!tryNormal && !tryMirrored) {
            return false;
        }
        if (tryNormal && matchesSince1_21List(inputItems, choices)) {
            return true;
        }
        return tryMirrored && matchesSince1_21List(inputItems, mirroredChoices);
    }

    /**
     * 把配方占槽掩码按偏移量平移到输入网格的坐标系
     */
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
                if (!testChoice(choice, inputItems.get(gRowOffset + col))) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean matchesSince1_21List(List<ItemStack> inputItems, @Nullable RecipeChoice[] patternChoices) {
        for (int i = 0; i < patternChoices.length; i++) {
            if (!testChoice(patternChoices[i], inputItems.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean testChoice(@Nullable RecipeChoice choice, ItemStack item) {
        return choice == null ? ItemHelper.isAir(item) : choice.test(item);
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
        for (int row = 0; row < height; row++) {
            StringBuilder line = new StringBuilder(width);
            for (int column = 0; column < width; column++) {
                line.append((char) ('a' + row * width + column));
            }
            shape[row] = line.toString();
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
            StringBuilder filteredLine = new StringBuilder(line.length());
            for (char ingredientKey : line.toCharArray()) {
                filteredLine.append(choiceMap.get(ingredientKey) == null ? ' ' : ingredientKey);
            }
            filteredShape[row] = filteredLine.toString();
        }
        return filteredShape;
    }

}
