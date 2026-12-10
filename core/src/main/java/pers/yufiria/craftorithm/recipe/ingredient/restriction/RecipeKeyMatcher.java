package pers.yufiria.craftorithm.recipe.ingredient.restriction;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 配方key匹配器，支持全局通配、命名空间通配、精确匹配与正则匹配
 * <p>
 * 部分配方（原版酿造、原版铁砧等）在事件里拿不到 key，调用方会传 null。
 * 这类「未知配方」只应被「匹配所有配方」的规则命中，由 {@link #matchesAny()} 判定，
 * 避免规则因为正则碰巧命中某个占位字符串而误拦。
 */
public sealed interface RecipeKeyMatcher {

    boolean matches(String recipeKeyStr);

    /**
     * 直接按 {@link NamespacedKey} 匹配，避免不必要的 {@link NamespacedKey#toString()} 分配。
     */
    default boolean matches(@Nullable NamespacedKey recipeKey) {
        if (recipeKey == null) {
            return matchesAny();
        }
        return matches(recipeKey.toString());
    }

    /**
     * 是否匹配所有配方。
     * 只有通配写法（{@code *} 与 {@code .*} 这类）返回 true。
     */
    default boolean matchesAny() {
        return false;
    }

    /**
     * 从字符串创建匹配器：
     * <ul>
     *   <li>{@code *} / {@code .*} / {@code ^.*$} → {@link MatchAll}</li>
     *   <li>{@code <ns>:.*} / {@code <ns>:.+} (可带 {@code ^}/{@code $}) → {@link NamespaceMatcher}</li>
     *   <li>纯字面量（不含正则元字符）→ {@link ExactMatcher}</li>
     *   <li>其余尝试编译为正则，语法非法时回退到 {@link ExactMatcher}</li>
     * </ul>
     */
    static RecipeKeyMatcher of(String patternStr) {
        String trimmed = patternStr.trim();
        if ("*".equals(trimmed) || ".*".equals(trimmed) || "^.*$".equals(trimmed)) {
            return MatchAll.INSTANCE;
        }
        NamespaceMatcher namespaceMatcher = tryParseNamespaceWildcard(patternStr);
        if (namespaceMatcher != null) {
            return namespaceMatcher;
        }
        if (isPlainLiteral(patternStr)) {
            return new ExactMatcher(patternStr);
        }
        try {
            Pattern pattern = Pattern.compile(patternStr);
            return new RegexMatcher(pattern);
        } catch (PatternSyntaxException e) {
            return new ExactMatcher(patternStr);
        }
    }

    /**
     * 批量创建匹配器
     */
    static List<RecipeKeyMatcher> ofList(List<String> patterns) {
        if (patterns == null || patterns.isEmpty()) {
            return List.of();
        }
        List<RecipeKeyMatcher> result = new ArrayList<>(patterns.size());
        for (String pattern : patterns) {
            result.add(of(pattern));
        }
        return List.copyOf(result);
    }

    private static boolean isPlainLiteral(String s) {
        if (s.isEmpty()) {
            return true;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean safe = (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9')
                || c == '_' || c == '-' || c == ':' || c == '/';
            if (!safe) {
                return false;
            }
        }
        return true;
    }

    private static @Nullable NamespaceMatcher tryParseNamespaceWildcard(String s) {
        int start = (!s.isEmpty() && s.charAt(0) == '^') ? 1 : 0;
        int end = (s.length() > start && s.charAt(s.length() - 1) == '$') ? s.length() - 1 : s.length();
        int len = end - start;
        if (len < 4) {
            return null;
        }
        // 识别 "<namespace>:.*" 或 "<namespace>:.+"
        char last = s.charAt(end - 1);
        if ((last != '*' && last != '+') || s.charAt(end - 2) != '.' || s.charAt(end - 3) != ':') {
            return null;
        }
        int nsEnd = end - 3;
        if (nsEnd <= start) {
            return null;
        }
        for (int i = start; i < nsEnd; i++) {
            char c = s.charAt(i);
            boolean validNsChar = (c >= 'a' && c <= 'z')
                || (c >= '0' && c <= '9')
                || c == '_' || c == '-';
            if (!validNsChar) {
                return null;
            }
        }
        return new NamespaceMatcher(s.substring(start, nsEnd), last == '+');
    }

    /**
     * 通配符 {@code *} / {@code .*}，匹配所有配方
     */
    record MatchAll() implements RecipeKeyMatcher {

        static final MatchAll INSTANCE = new MatchAll();

        @Override
        public boolean matches(String recipeKeyStr) {
            return true;
        }

        @Override
        public boolean matches(@Nullable NamespacedKey recipeKey) {
            return true;
        }

        @Override
        public boolean matchesAny() {
            return true;
        }
    }

    /**
     * 命名空间通配符（如 {@code minecraft:.*}），按 {@link NamespacedKey#getNamespace()} 零分配匹配
     */
    record NamespaceMatcher(String namespace, boolean requireNonEmptyKey) implements RecipeKeyMatcher {

        public NamespaceMatcher(String namespace) {
            this(namespace, false);
        }

        @Override
        public boolean matches(String recipeKeyStr) {
            int nsLen = namespace.length();
            int minLen = requireNonEmptyKey ? nsLen + 2 : nsLen + 1;
            return recipeKeyStr.length() >= minLen
                && recipeKeyStr.charAt(nsLen) == ':'
                && recipeKeyStr.startsWith(namespace);
        }

        @Override
        public boolean matches(@Nullable NamespacedKey recipeKey) {
            return recipeKey != null && namespace.equals(recipeKey.getNamespace());
        }
    }

    final class RegexMatcher implements RecipeKeyMatcher {

        /**
         * 等价于「匹配所有配方」的常见正则写法
         */
        private static final Set<String> MATCH_ALL_PATTERNS = Set.of(".*", ".+", "^.*$", "^.+$");

        private final Pattern pattern;
        private final boolean matchesAny;

        public RegexMatcher(Pattern pattern) {
            this.pattern = Objects.requireNonNull(pattern);
            this.matchesAny = MATCH_ALL_PATTERNS.contains(pattern.pattern().trim());
        }

        public Pattern pattern() {
            return pattern;
        }

        @Override
        public boolean matches(String recipeKeyStr) {
            return pattern.matcher(recipeKeyStr).matches();
        }

        @Override
        public boolean matchesAny() {
            return matchesAny;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            return o instanceof RegexMatcher that && pattern.equals(that.pattern);
        }

        @Override
        public int hashCode() {
            return pattern.hashCode();
        }

        @Override
        public String toString() {
            return "RegexMatcher[pattern=" + pattern + "]";
        }
    }

    final class ExactMatcher implements RecipeKeyMatcher {

        private final String expected;
        private final @Nullable NamespacedKey expectedKey;

        public ExactMatcher(String expected) {
            this.expected = Objects.requireNonNull(expected);
            this.expectedKey = NamespacedKey.fromString(expected);
        }

        public String expected() {
            return expected;
        }

        public @Nullable NamespacedKey expectedKey() {
            return expectedKey;
        }

        @Override
        public boolean matches(String recipeKeyStr) {
            return expected.equals(recipeKeyStr);
        }

        @Override
        public boolean matches(@Nullable NamespacedKey recipeKey) {
            if (recipeKey == null) {
                return false;
            }
            if (expectedKey != null) {
                return expectedKey.equals(recipeKey);
            }
            return expected.equals(recipeKey.toString());
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            return o instanceof ExactMatcher that && expected.equals(that.expected);
        }

        @Override
        public int hashCode() {
            return expected.hashCode();
        }

        @Override
        public String toString() {
            return "ExactMatcher[expected=" + expected + "]";
        }
    }

}
