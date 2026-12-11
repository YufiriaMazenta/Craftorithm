package pers.yufiria.craftorithm.recipe;

import java.util.*;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.BiConsumer;

/**
 * 专门用于存储RecipeType相关的map, 使用{@link RecipeType#typeId()}作为数组索引。
 * 读操作完全无锁（单次 volatile 数组读取），写操作串行化并维护活跃槽位 bitset 以实现 O(活跃数) 遍历。
 */
public class RecipeTypeMap<K extends RecipeType, V> implements Map<K, V> {

    private static final int MAX_ID = 256;
    private static final int CAPACITY = MAX_ID + 1;
    private static final int WORD_COUNT = (CAPACITY + 63) >>> 6; // 5 longs cover [0, 319]
    private static final Object NULL_VALUE = new Object();

    private final AtomicReferenceArray<Object> keys = new AtomicReferenceArray<>(CAPACITY);
    private final AtomicReferenceArray<Object> table = new AtomicReferenceArray<>(CAPACITY);
    private final AtomicLongArray occupiedWords = new AtomicLongArray(WORD_COUNT);
    private final Object writeLock = new Object();
    private volatile int size = 0;

    private final Set<K> keySetView = new KeySetView();
    private final Collection<V> valuesView = new ValuesView();
    private final Set<Entry<K, V>> entrySetView = new EntrySetView();

    private void validateId(int typeId) {
        if (typeId < 0 || typeId > MAX_ID) {
            throw new IllegalArgumentException("typeId must in [0, " + MAX_ID + "]");
        }
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public boolean isEmpty() {
        return size == 0;
    }

    @Override
    public boolean containsKey(Object key) {
        if (!(key instanceof RecipeType recipeType)) {
            return false;
        }
        int typeId = recipeType.typeId();
        if (typeId < 0 || typeId > MAX_ID) {
            return false;
        }
        return keys.get(typeId) != null;
    }

    @Override
    public boolean containsValue(Object value) {
        if (size == 0) {
            return false;
        }
        Object target = (value == null) ? NULL_VALUE : value;
        for (int w = 0; w < WORD_COUNT; w++) {
            long word = occupiedWords.get(w);
            while (word != 0L) {
                int bit = Long.numberOfTrailingZeros(word);
                int idx = (w << 6) + bit;
                if (idx <= MAX_ID && Objects.equals(table.get(idx), target)) {
                    return true;
                }
                word &= (word - 1L);
            }
        }
        return false;
    }

    @Override
    @SuppressWarnings("unchecked")
    public V get(Object key) {
        if (!(key instanceof RecipeType recipeType)) {
            return null;
        }
        int typeId = recipeType.typeId();
        if (typeId < 0 || typeId > MAX_ID) {
            return null;
        }
        Object value = table.get(typeId);
        return (value == NULL_VALUE) ? null : (V) value;
    }

    @Override
    @SuppressWarnings("unchecked")
    public V put(K key, V value) {
        int typeId = key.typeId();
        validateId(typeId);
        Object newValue = (value == null) ? NULL_VALUE : value;
        synchronized (writeLock) {
            Object oldValue = table.get(typeId);
            boolean existed = keys.get(typeId) != null;
            // 先写值再写键和位图，保证无锁读者见到键存在时值已发布
            table.set(typeId, newValue);
            keys.set(typeId, key);
            if (!existed) {
                int w = typeId >>> 6;
                occupiedWords.set(w, occupiedWords.get(w) | (1L << (typeId & 63)));
                size = size + 1;
            }
            return (oldValue == NULL_VALUE) ? null : (V) oldValue;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public V remove(Object key) {
        if (!(key instanceof RecipeType recipeType)) {
            return null;
        }
        int typeId = recipeType.typeId();
        if (typeId < 0 || typeId > MAX_ID) {
            return null;
        }
        return removeByIndex(typeId);
    }

    @SuppressWarnings("unchecked")
    private V removeByIndex(int typeId) {
        synchronized (writeLock) {
            Object oldValue = table.get(typeId);
            if (keys.get(typeId) != null) {
                int w = typeId >>> 6;
                occupiedWords.set(w, occupiedWords.get(w) & ~(1L << (typeId & 63)));
                keys.set(typeId, null);
                table.set(typeId, null);
                size = size - 1;
            }
            return (oldValue == NULL_VALUE) ? null : (V) oldValue;
        }
    }

    @Override
    public void putAll(Map<? extends K, ? extends V> m) {
        m.forEach(this::put);
    }

    @Override
    public void clear() {
        synchronized (writeLock) {
            if (size == 0) {
                return;
            }
            for (int w = 0; w < WORD_COUNT; w++) {
                long word = occupiedWords.get(w);
                if (word == 0L) {
                    continue;
                }
                occupiedWords.set(w, 0L);
                while (word != 0L) {
                    int bit = Long.numberOfTrailingZeros(word);
                    int idx = (w << 6) + bit;
                    if (idx <= MAX_ID) {
                        keys.set(idx, null);
                        table.set(idx, null);
                    }
                    word &= (word - 1L);
                }
            }
            size = 0;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void forEach(BiConsumer<? super K, ? super V> action) {
        Objects.requireNonNull(action);
        if (size == 0) {
            return;
        }
        for (int w = 0; w < WORD_COUNT; w++) {
            long word = occupiedWords.get(w);
            while (word != 0L) {
                int bit = Long.numberOfTrailingZeros(word);
                int idx = (w << 6) + bit;
                if (idx <= MAX_ID) {
                    Object k = keys.get(idx);
                    if (k != null) {
                        Object v = table.get(idx);
                        if (v != null) {
                            action.accept((K) k, v == NULL_VALUE ? null : (V) v);
                        }
                    }
                }
                word &= (word - 1L);
            }
        }
    }

    private int nextOccupiedIndex(int fromIndex) {
        if (fromIndex > MAX_ID) {
            return -1;
        }
        int w = fromIndex >>> 6;
        long word = occupiedWords.get(w) & (~0L << (fromIndex & 63));
        while (true) {
            if (word != 0L) {
                int idx = (w << 6) + Long.numberOfTrailingZeros(word);
                return idx <= MAX_ID ? idx : -1;
            }
            if (++w >= WORD_COUNT) {
                return -1;
            }
            word = occupiedWords.get(w);
        }
    }

    // ==================== 视图集合 ====================

    @Override
    public Set<K> keySet() {
        return keySetView;
    }

    @Override
    public Collection<V> values() {
        return valuesView;
    }

    @Override
    public Set<Entry<K, V>> entrySet() {
        return entrySetView;
    }

    private final class KeySetView extends AbstractSet<K> {
        @Override
        public Iterator<K> iterator() {
            return new KeyIterator();
        }

        @Override
        public int size() {
            return RecipeTypeMap.this.size();
        }

        @Override
        public boolean contains(Object o) {
            return containsKey(o);
        }

        @Override
        public boolean remove(Object o) {
            return RecipeTypeMap.this.remove(o) != null;
        }

        @Override
        public void clear() {
            RecipeTypeMap.this.clear();
        }
    }

    private final class ValuesView extends AbstractCollection<V> {
        @Override
        public Iterator<V> iterator() {
            return new ValuesIterator();
        }

        @Override
        public int size() {
            return RecipeTypeMap.this.size();
        }

        @Override
        public boolean contains(Object o) {
            return containsValue(o);
        }

        @Override
        public void clear() {
            RecipeTypeMap.this.clear();
        }
    }

    private final class EntrySetView extends AbstractSet<Entry<K, V>> {
        @Override
        public Iterator<Entry<K, V>> iterator() {
            return new EntryIterator();
        }

        @Override
        public int size() {
            return RecipeTypeMap.this.size();
        }

        @Override
        public boolean contains(Object o) {
            if (!(o instanceof Entry<?, ?> e) || !(e.getKey() instanceof RecipeType rt)) {
                return false;
            }
            int typeId = rt.typeId();
            if (typeId < 0 || typeId > MAX_ID) {
                return false;
            }
            Object raw = table.get(typeId);
            if (raw == null) {
                return false;
            }
            return Objects.equals(raw == NULL_VALUE ? null : raw, e.getValue());
        }

        @Override
        public boolean remove(Object o) {
            if (!(o instanceof Entry<?, ?> e) || !(e.getKey() instanceof RecipeType rt)) {
                return false;
            }
            int typeId = rt.typeId();
            if (typeId < 0 || typeId > MAX_ID) {
                return false;
            }
            synchronized (writeLock) {
                Object raw = table.get(typeId);
                if (raw == null || !Objects.equals(raw == NULL_VALUE ? null : raw, e.getValue())) {
                    return false;
                }
                removeByIndex(typeId);
                return true;
            }
        }

        @Override
        public void clear() {
            RecipeTypeMap.this.clear();
        }
    }

    // ==================== 迭代器实现 ====================

    private abstract class BaseSlotIterator<T> implements Iterator<T> {
        private int cursor = 0;
        protected int nextIndex = -1;
        protected Object nextKey = null;
        protected Object nextValue = null;
        protected int lastRet = -1;

        @Override
        public boolean hasNext() {
            if (nextIndex != -1) {
                return true;
            }
            while (cursor <= MAX_ID) {
                int idx = nextOccupiedIndex(cursor);
                if (idx == -1) {
                    cursor = MAX_ID + 1;
                    return false;
                }
                cursor = idx + 1;
                Object k = keys.get(idx);
                if (k != null) {
                    Object v = table.get(idx);
                    if (v != null) {
                        // 在 hasNext() 中成对捕获快照，避免与并发 remove() 交错导致 next() 返回 null 键
                        nextIndex = idx;
                        nextKey = k;
                        nextValue = v;
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        public void remove() {
            if (lastRet == -1) {
                throw new IllegalStateException();
            }
            removeByIndex(lastRet);
            lastRet = -1;
        }
    }

    private final class KeyIterator extends BaseSlotIterator<K> {
        @Override
        @SuppressWarnings("unchecked")
        public K next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            lastRet = nextIndex;
            K key = (K) nextKey;
            nextIndex = -1;
            nextKey = null;
            nextValue = null;
            return key;
        }
    }

    private final class ValuesIterator extends BaseSlotIterator<V> {
        @Override
        @SuppressWarnings("unchecked")
        public V next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            lastRet = nextIndex;
            Object value = nextValue;
            nextIndex = -1;
            nextKey = null;
            nextValue = null;
            return (value == NULL_VALUE) ? null : (V) value;
        }
    }

    private final class EntryIterator extends BaseSlotIterator<Entry<K, V>> {
        @Override
        @SuppressWarnings("unchecked")
        public Entry<K, V> next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            lastRet = nextIndex;
            K key = (K) nextKey;
            Object value = nextValue;
            nextIndex = -1;
            nextKey = null;
            nextValue = null;
            V actualValue = (value == NULL_VALUE) ? null : (V) value;
            return new AbstractMap.SimpleImmutableEntry<>(key, actualValue);
        }
    }

}
