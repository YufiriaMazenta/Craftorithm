package pers.yufiria.craftorithm.item;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 物品提供源公共基类：提供命名空间管理与有界 {@link NamespacedItemId} 缓存，
 * 避免配方匹配热路径上重复拼接字符串和分配 {@link NamespacedItemId} 对象。
 */
public abstract class AbstractItemProvider implements ItemProvider {

    private static final int MAX_ID_CACHE_SIZE = 8192;

    private final @NotNull String namespace;
    private final ConcurrentHashMap<String, NamespacedItemId> idCache = new ConcurrentHashMap<>();

    protected AbstractItemProvider(@NotNull String namespace) {
        this.namespace = namespace;
    }

    @Override
    public final @NotNull String namespace() {
        return namespace;
    }

    @Override
    public final @Nullable NamespacedItemId matchItemId(ItemStack itemStack) {
        return cachedId(resolveRawItemId(itemStack));
    }

    /**
     * 从物品中提取该提供源下的原始物品 ID（不含提供源命名空间），不匹配时返回 null。
     */
    protected abstract @Nullable String resolveRawItemId(@NotNull ItemStack itemStack);

    protected final @Nullable NamespacedItemId cachedId(@Nullable String rawId) {
        if (rawId == null || rawId.isEmpty()) {
            return null;
        }
        NamespacedItemId cached = idCache.get(rawId);
        if (cached != null) {
            return cached;
        }
        NamespacedItemId created = NamespacedItemId.of(namespace, rawId);
        if (idCache.size() < MAX_ID_CACHE_SIZE) {
            NamespacedItemId existing = idCache.putIfAbsent(rawId, created);
            if (existing != null) {
                return existing;
            }
        }
        return created;
    }

    @Override
    public void clearCache() {
        idCache.clear();
    }

}
