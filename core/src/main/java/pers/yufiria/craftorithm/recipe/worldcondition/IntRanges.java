package pers.yufiria.craftorithm.recipe.worldcondition;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.recipe.exception.RecipeLoadException;

import java.util.*;

/**
 * 一组闭区间，命中任意一个即通过
 * <p>
 * 配置里写一个数字表示等于该数字，写 {@code min} / {@code max} 表示范围（只写一边即单边限制），
 * 也可以写成上述两者的列表。构造期合并重叠/相邻区间并展开为原始 int 数组以加速热路径判定。
 */
public final class IntRanges {

    private final List<IntRange> ranges;
    private final int[] mins;
    private final int[] maxs;
    private final int singleMin;
    private final int singleMax;

    public IntRanges(List<IntRange> ranges) {
        this.ranges = List.copyOf(ranges);
        if (this.ranges.isEmpty()) {
            this.mins = new int[0];
            this.maxs = new int[0];
            this.singleMin = 1;
            this.singleMax = 0;
        } else if (this.ranges.size() == 1) {
            IntRange only = this.ranges.get(0);
            this.mins = new int[]{only.min()};
            this.maxs = new int[]{only.max()};
            this.singleMin = only.min();
            this.singleMax = only.max();
        } else {
            List<IntRange> sorted = new ArrayList<>(this.ranges);
            sorted.sort(Comparator.comparingInt(IntRange::min).thenComparingInt(IntRange::max));
            List<IntRange> merged = new ArrayList<>(sorted.size());
            int curMin = sorted.get(0).min();
            int curMax = sorted.get(0).max();
            for (int i = 1; i < sorted.size(); i++) {
                IntRange next = sorted.get(i);
                if ((long) next.min() <= (long) curMax + 1L) {
                    if (next.max() > curMax) {
                        curMax = next.max();
                    }
                } else {
                    merged.add(new IntRange(curMin, curMax));
                    curMin = next.min();
                    curMax = next.max();
                }
            }
            merged.add(new IntRange(curMin, curMax));
            int n = merged.size();
            this.mins = new int[n];
            this.maxs = new int[n];
            for (int i = 0; i < n; i++) {
                IntRange r = merged.get(i);
                this.mins[i] = r.min();
                this.maxs[i] = r.max();
            }
            this.singleMin = this.mins[0];
            this.singleMax = this.maxs[0];
        }
    }

    public List<IntRange> ranges() {
        return ranges;
    }

    public boolean contains(int value) {
        int len = mins.length;
        if (len == 1) {
            return value >= singleMin && value <= singleMax;
        }
        for (int i = 0; i < len; i++) {
            if (value < mins[i]) {
                return false; // 区间按 min 升序排列，可提前退出
            }
            if (value <= maxs[i]) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof IntRanges that && ranges.equals(that.ranges);
    }

    @Override
    public int hashCode() {
        return ranges.hashCode();
    }

    @Override
    public String toString() {
        return "IntRanges[ranges=" + ranges + "]";
    }

    public static IntRanges parse(ConfigurationSection section, String key) {
        List<IntRange> ranges = new ArrayList<>();
        collect(section, key, section.get(key), ranges);
        if (ranges.isEmpty()) {
            throw new RecipeLoadException(ConditionValues.path(section, key) + " requires at least one value");
        }
        return new IntRanges(ranges);
    }

    private static void collect(ConfigurationSection section, String key, Object node, List<IntRange> ranges) {
        if (node instanceof Collection<?> values) {
            for (Object value : values) {
                collect(section, key, value, ranges);
            }
            return;
        }
        Map<?, ?> bounds = boundsOf(node);
        if (bounds != null) {
            ranges.add(parseRange(section, key, bounds));
            return;
        }
        if (node instanceof Integer value) {
            ranges.add(new IntRange(value, value));
            return;
        }
        throw ConditionValues.invalid(section, key, node);
    }

    /**
     * 取出 min/max 所在的键值表
     * <p>
     * 直接写在配置节下的映射会被解析成配置节，而列表里的映射只是原始的 Map
     */
    private static @Nullable Map<?, ?> boundsOf(Object node) {
        if (node instanceof ConfigurationSection rangeSection) {
            return rangeSection.getValues(false);
        }
        if (node instanceof Map<?, ?> map) {
            return map;
        }
        return null;
    }

    private static IntRange parseRange(ConfigurationSection section, String key, Map<?, ?> bounds) {
        for (Object field : bounds.keySet()) {
            if (!"min".equals(field) && !"max".equals(field)) {
                throw new RecipeLoadException(
                    ConditionValues.path(section, key) + " only supports 'min' and 'max', got '" + field + "'"
                );
            }
        }
        Integer min = readBound(section, key, bounds, "min");
        Integer max = readBound(section, key, bounds, "max");
        if (min == null && max == null) {
            throw new RecipeLoadException(
                ConditionValues.path(section, key) + " requires at least one of 'min' and 'max'"
            );
        }
        int lowerBound = min == null ? Integer.MIN_VALUE : min;
        int upperBound = max == null ? Integer.MAX_VALUE : max;
        if (lowerBound > upperBound) {
            throw new RecipeLoadException(
                ConditionValues.path(section, key) + " has min (" + lowerBound + ") greater than max (" + upperBound + ")"
            );
        }
        return new IntRange(lowerBound, upperBound);
    }

    private static Integer readBound(ConfigurationSection section, String key, Map<?, ?> bounds, String bound) {
        Object value = bounds.get(bound);
        if (value == null) {
            return null;
        }
        if (value instanceof Integer intValue) {
            return intValue;
        }
        throw new RecipeLoadException(ConditionValues.path(section, key) + "." + bound + " must be an integer");
    }

}
