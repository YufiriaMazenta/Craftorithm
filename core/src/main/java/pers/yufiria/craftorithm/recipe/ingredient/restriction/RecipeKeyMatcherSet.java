package pers.yufiria.craftorithm.recipe.ingredient.restriction;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 预编译的配方 Key 匹配器集合：把精确匹配、命名空间通配和全局通配拆分为 O(1) 零分配查询，
 * 仅在存在正则规则时才回退到 {@link NamespacedKey#toString()}。
 */
public final class RecipeKeyMatcherSet {

    private static final RecipeKeyMatcher[] EMPTY_MATCHERS = new RecipeKeyMatcher[0];

    private final boolean matchesAny;
    private final boolean empty;
    private final @Nullable NamespacedKey singleExactKey;
    private final @Nullable Set<NamespacedKey> exactKeys;
    private final @Nullable String singleNamespace;
    private final @Nullable Set<String> namespaces;
    private final RecipeKeyMatcher[] fallbackMatchers;

    private RecipeKeyMatcherSet(
        boolean matchesAny,
        boolean empty,
        @Nullable NamespacedKey singleExactKey,
        @Nullable Set<NamespacedKey> exactKeys,
        @Nullable String singleNamespace,
        @Nullable Set<String> namespaces,
        RecipeKeyMatcher[] fallbackMatchers
    ) {
        this.matchesAny = matchesAny;
        this.empty = empty;
        this.singleExactKey = singleExactKey;
        this.exactKeys = exactKeys;
        this.singleNamespace = singleNamespace;
        this.namespaces = namespaces;
        this.fallbackMatchers = fallbackMatchers;
    }

    public static RecipeKeyMatcherSet of(List<RecipeKeyMatcher> matchers) {
        if (matchers == null || matchers.isEmpty()) {
            return new RecipeKeyMatcherSet(false, true, null, null, null, null, EMPTY_MATCHERS);
        }

        Set<NamespacedKey> exactSet = null;
        Set<String> nsSet = null;
        List<RecipeKeyMatcher> fallbacks = null;

        for (RecipeKeyMatcher matcher : matchers) {
            if (matcher.matchesAny()) {
                return new RecipeKeyMatcherSet(true, false, null, null, null, null, EMPTY_MATCHERS);
            }
            if (matcher instanceof RecipeKeyMatcher.ExactMatcher exact && exact.expectedKey() != null) {
                if (exactSet == null) {
                    exactSet = new HashSet<>();
                }
                exactSet.add(exact.expectedKey());
            } else if (matcher instanceof RecipeKeyMatcher.NamespaceMatcher nsMatcher) {
                if (nsSet == null) {
                    nsSet = new HashSet<>();
                }
                nsSet.add(nsMatcher.namespace());
            } else {
                if (fallbacks == null) {
                    fallbacks = new ArrayList<>();
                }
                fallbacks.add(matcher);
            }
        }

        NamespacedKey singleKey = null;
        Set<NamespacedKey> multiKeys = null;
        if (exactSet != null) {
            if (exactSet.size() == 1) {
                singleKey = exactSet.iterator().next();
            } else {
                multiKeys = Set.copyOf(exactSet);
            }
        }

        String singleNs = null;
        Set<String> multiNs = null;
        if (nsSet != null) {
            if (nsSet.size() == 1) {
                singleNs = nsSet.iterator().next();
            } else {
                multiNs = Set.copyOf(nsSet);
            }
        }

        RecipeKeyMatcher[] fallbackArr = fallbacks == null ? EMPTY_MATCHERS : fallbacks.toArray(EMPTY_MATCHERS);
        boolean isEmpty = singleKey == null && multiKeys == null && singleNs == null && multiNs == null && fallbackArr.length == 0;
        return new RecipeKeyMatcherSet(false, isEmpty, singleKey, multiKeys, singleNs, multiNs, fallbackArr);
    }

    public boolean matches(@Nullable NamespacedKey recipeKey) {
        if (matchesAny) {
            return true;
        }
        if (recipeKey == null || empty) {
            return false;
        }
        if (singleExactKey != null) {
            if (singleExactKey.equals(recipeKey)) {
                return true;
            }
        } else if (exactKeys != null && exactKeys.contains(recipeKey)) {
            return true;
        }
        if (singleNamespace != null) {
            if (singleNamespace.equals(recipeKey.getNamespace())) {
                return true;
            }
        } else if (namespaces != null && namespaces.contains(recipeKey.getNamespace())) {
            return true;
        }
        if (fallbackMatchers.length == 0) {
            return false;
        }
        String keyStr = recipeKey.toString();
        for (RecipeKeyMatcher matcher : fallbackMatchers) {
            if (matcher.matches(keyStr)) {
                return true;
            }
        }
        return false;
    }

}
