package pers.yufiria.craftorithm.util;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public class CollectionsUtils {

    public static Map<String, String> newStringHashMap(String... str) {
        if ((str.length & 1) != 0) {
            throw new IllegalArgumentException("Must be an even number of arguments");
        }
        Map<String, String> hashMap = HashMap.newHashMap(str.length >> 1);
        for (int i = 0; i < str.length; i += 2) {
            hashMap.put(str[i], str[i + 1]);
        }
        return hashMap;
    }

    /**
     * 移除二维列表首尾的全空白行（保留中间的空行）
     *
     * @param grid    二维列表
     * @param isEmpty 判断元素是否为空的谓词
     */
    public static <T> void trimEmptyRows(List<List<T>> grid, Predicate<T> isEmpty) {
        while (!grid.isEmpty() && isRowEmpty(grid.getFirst(), isEmpty)) {
            grid.removeFirst();
        }
        while (!grid.isEmpty() && isRowEmpty(grid.getLast(), isEmpty)) {
            grid.removeLast();
        }
    }

    private static <T> boolean isRowEmpty(List<T> row, Predicate<T> isEmpty) {
        for (int i = 0, size = row.size(); i < size; i++) {
            if (!isEmpty.test(row.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * 移除二维列表首尾的全空白列（保留中间的空列）
     *
     * @param grid    二维列表
     * @param isEmpty 判断元素是否为空的谓词
     */
    public static <T> void trimEmptyColumns(List<List<T>> grid, Predicate<T> isEmpty) {
        int rowCount = grid.size();
        if (rowCount == 0) {
            return;
        }
        int firstNonEmpty = Integer.MAX_VALUE;
        int lastNonEmpty = -1;
        for (int r = 0; r < rowCount; r++) {
            List<T> row = grid.get(r);
            int rowSize = row.size();
            for (int c = 0; c < rowSize; c++) {
                if (!isEmpty.test(row.get(c))) {
                    if (c < firstNonEmpty) {
                        firstNonEmpty = c;
                    }
                    if (c > lastNonEmpty) {
                        lastNonEmpty = c;
                    }
                }
            }
        }
        if (lastNonEmpty < 0) {
            grid.clear();
            return;
        }
        for (int r = 0; r < rowCount; r++) {
            List<T> row = grid.get(r);
            int rowSize = row.size();
            if (rowSize > lastNonEmpty + 1) {
                row.subList(lastNonEmpty + 1, rowSize).clear();
            }
            if (firstNonEmpty > 0) {
                row.subList(0, Math.min(firstNonEmpty, row.size())).clear();
            }
        }
    }

    /**
     * 移除二维列表首尾的全空白行和列（保留中间的空白行/列）
     *
     * @param grid    二维列表
     * @param isEmpty 判断元素是否为空的谓词
     */
    public static <T> void trimEmptyBorders(List<List<T>> grid, Predicate<T> isEmpty) {
        trimEmptyRows(grid, isEmpty);
        trimEmptyColumns(grid, isEmpty);
    }

}
