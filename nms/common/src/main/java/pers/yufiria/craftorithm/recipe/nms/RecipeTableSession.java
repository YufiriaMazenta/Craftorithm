package pers.yufiria.craftorithm.recipe.nms;

import crypticlib.CrypticLib;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 以整表替换的方式改写服务端配方表。
 * <p>
 * Folia 上每个 region 线程都会查询配方, 原地增删会让别的线程读到完成一半的表并抛出
 * ConcurrentModificationException。所以改动都落在私有副本上, 结束时重建一张表并整体替换引用,
 * 读者只会看到完整的旧表或完整的新表。
 * <p>
 * {@link #start()} 与 {@link #end()} 之间是一轮会话, 期间的增删只记成差异, 结束时发布一次;
 * 没有会话时单条增删也走"复制当前表再发布"。发布以结束那一刻的表为底, 只合并本轮差异,
 * 因此会话期间由其它路径增删的配方既不会被覆盖, 也不会被复活。
 *
 * @param <T> 配方表里保存的元素类型, 如 RecipeHolder 或 IRecipe
 */
public final class RecipeTableSession<T> {

    /**
     * 新增条目在同类配方中的位置, 需与服务端 addRecipe 的语义保持一致
     */
    public enum Order {
        /**
         * 追加到同类配方末尾, 越晚注册优先级越低
         */
        APPEND,
        /**
         * 插入到同类配方最前, 越晚注册优先级越高
         */
        PREPEND
    }

    private final Order order;
    private final Function<T, Object> keyOf;
    private final Supplier<? extends Collection<T>> snapshotter;
    private final Consumer<List<T>> publisher;

    //正在批量写入的会话, 用来发现增删落到了别的表上
    private static final AtomicReference<RecipeTableSession<?>> UPDATING = new AtomicReference<>();
    private static final AtomicBoolean UPDATING_MISMATCH_WARNED = new AtomicBoolean(false);

    private final Object lock = new Object();
    private int depth;
    //会话开始时的配方 id, 用于判断删除的条目是否存在
    private Set<Object> startKeys;
    //本轮新增的条目, 按注册顺序
    private LinkedHashMap<Object, T> added;
    //本轮要删掉的配方 id, 结束时统一删
    private Set<Object> removed;

    /**
     * @param order       新增条目的位置
     * @param keyOf       取配方 id, 用于去重
     * @param snapshotter 读取服务端当前的完整配方表
     * @param publisher   用给定的完整列表重建配方表并替换引用
     */
    public RecipeTableSession(Order order, Function<T, Object> keyOf,
                              Supplier<? extends Collection<T>> snapshotter,
                              Consumer<List<T>> publisher) {
        this.order = order;
        this.keyOf = keyOf;
        this.snapshotter = snapshotter;
        this.publisher = publisher;
    }

    /**
     * 开启一轮更新会话, 可嵌套
     */
    public void start() {
        synchronized (lock) {
            if (depth > 0) {
                depth++;
                return;
            }
            //先取快照再进入会话: 取快照失败时若已计数, 差异表还是空的, 结束时会二次抛错盖掉原始异常
            startKeys = keySet();
            added = new LinkedHashMap<>();
            removed = new LinkedHashSet<>();
            depth = 1;
            UPDATING.set(this);
        }
    }

    /**
     * 结束一轮更新会话, 最外层结束时仅在有实际变更时发布本轮累积的改动
     */
    public void end() {
        synchronized (lock) {
            if (depth == 0 || --depth > 0) {
                return;
            }
            List<T> table = null;
            try {
                if (!added.isEmpty() || !removed.isEmpty()) {
                    table = assemble(snapshot());
                }
            } finally {
                startKeys = null;
                added = null;
                removed = null;
                UPDATING.compareAndSet(this, null);
            }
            if (table != null) {
                publisher.accept(table);
            }
        }
    }

    public void add(T value) {
        Object key = keyOf.apply(value);
        synchronized (lock) {
            if (depth > 0) {
                //会话开始时就在表里、且本轮没被删掉的条目算被覆盖; 本轮新增的条目被同名覆盖也算
                if (added.containsKey(key) || (startKeys.contains(key) && !removed.contains(key))) {
                    warnOverride(key);
                }
                removed.remove(key);
                added.put(key, value);
                return;
            }
            warnIfUpdatingElsewhere();
            LinkedHashMap<Object, T> table = snapshot();
            if (table.remove(key) != null) {
                warnOverride(key);
            }
            List<T> next;
            if (order == Order.APPEND) {
                table.put(key, value);
                next = new ArrayList<>(table.values());
            } else {
                next = new ArrayList<>(table.size() + 1);
                next.add(value);
                next.addAll(table.values());
            }
            publisher.accept(next);
        }
    }

    /**
     * 删除一条配方
     *
     * @return 会话开始时表里是否有这个 id; 本轮刚新增的条目被撤销也算成功
     */
    public boolean remove(Object key) {
        synchronized (lock) {
            if (depth > 0) {
                if (added.remove(key) != null) {
                    //会话开始时就在表里的条目被撤销后, 要补记进删除表, 后面再注册同 id 时才会按覆盖提示
                    if (startKeys.contains(key)) {
                        removed.add(key);
                    }
                    return true;
                }
                if (!startKeys.contains(key)) {
                    return false;
                }
                //记进删除表, 结束时统一删
                removed.add(key);
                return true;
            }
            warnIfUpdatingElsewhere();
            LinkedHashMap<Object, T> table = snapshot();
            if (table.remove(key) == null) {
                return false;
            }
            publisher.accept(new ArrayList<>(table.values()));
            return true;
        }
    }

    /**
     * 直接从服务端配方表快照提取全部 Bukkit {@link NamespacedKey}，避免逐条物化 Bukkit Recipe 对象
     */
    public Set<NamespacedKey> snapshotBukkitKeys() {
        Collection<T> values = snapshotter.get();
        Set<NamespacedKey> keys = HashSet.newHashSet(values.size());
        for (T value : values) {
            NamespacedKey key = parseNmsKey(keyOf.apply(value));
            if (key != null) {
                keys.add(key);
            }
        }
        return keys;
    }

    public static @Nullable NamespacedKey parseNmsKey(Object key) {
        if (key == null) {
            return null;
        }
        return NamespacedKey.fromString(displayKey(key));
    }

    /**
     * 会话外的增删会逐条重建整张表。若此时另一张表正在写入, 说明增删走错了表, 提示一次
     */
    private void warnIfUpdatingElsewhere() {
        RecipeTableSession<?> updating = UPDATING.get();
        if (updating == null || updating == this) {
            return;
        }
        if (UPDATING_MISMATCH_WARNED.compareAndSet(false, true)) {
            CrypticLib.warn("Recipe add/remove went to a recipe table that is not under update, the whole table will be rebuilt for every entry. Accessors must share one RecipeTableSession");
        }
    }

    private void warnOverride(Object key) {
        CrypticLib.warn(
            "Recipe <recipe_key> overrides an existing recipe with the same id",
            Map.of("<recipe_key>", displayKey(key))
        );
    }

    /**
     * 1.21.2 起配方 id 是 ResourceKey, 它的 toString 形如 ResourceKey[minecraft:recipe / ns:path], 日志里只取位置部分
     */
    private static String displayKey(Object key) {
        String keyStr = key.toString();
        int separator = keyStr.indexOf(" / ");
        if (keyStr.startsWith("ResourceKey[") && separator > 0 && keyStr.endsWith("]")) {
            return keyStr.substring(separator + 3, keyStr.length() - 1);
        }
        return keyStr;
    }

    private Set<Object> keySet() {
        Collection<T> values = snapshotter.get();
        Set<Object> keys = HashSet.newHashSet(values.size());
        for (T value : values) {
            keys.add(keyOf.apply(value));
        }
        return keys;
    }

    private LinkedHashMap<Object, T> snapshot() {
        Collection<T> values = snapshotter.get();
        LinkedHashMap<Object, T> table = LinkedHashMap.newLinkedHashMap(values.size());
        for (T value : values) {
            table.put(keyOf.apply(value), value);
        }
        return table;
    }

    /**
     * 把本轮差异合并到给定表上, 其它路径的增删都保留。
     * 新增条目按 {@link Order} 放到同类配方的最前或末尾
     */
    private List<T> assemble(LinkedHashMap<Object, T> table) {
        for (Object key : removed) {
            table.remove(key);
        }
        if (order == Order.PREPEND) {
            for (Object key : added.keySet()) {
                table.remove(key);
            }
            List<T> result = new ArrayList<>(added.size() + table.size());
            for (T value : added.sequencedValues().reversed()) {
                result.add(value);
            }
            result.addAll(table.values());
            return result;
        }
        for (Map.Entry<Object, T> entry : added.entrySet()) {
            //后注册的排到末尾, 覆盖同名条目时也要挪过去
            table.remove(entry.getKey());
            table.put(entry.getKey(), entry.getValue());
        }
        return new ArrayList<>(table.values());
    }

}
