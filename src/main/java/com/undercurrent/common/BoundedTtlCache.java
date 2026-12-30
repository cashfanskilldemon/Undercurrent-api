package com.undercurrent.common;

import java.util.LinkedHashMap;
import java.util.Map;

/** 轻量线程安全 LRU + TTL 内存缓存（无外部依赖，避免无界 Map 泄漏和 clear() 惊群） */
public class BoundedTtlCache<K, V> {

    private record Entry<V>(V value, long expiresAt) {}

    private final Map<K, Entry<V>> map;

    public BoundedTtlCache(int maxEntries) {
        this.map = new LinkedHashMap<>(Math.min(64, maxEntries), 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, Entry<V>> eldest) {
                return size() > maxEntries;
            }
        };
    }

    public synchronized V get(K key) {
        Entry<V> e = map.get(key);
        if (e == null) return null;
        if (e.expiresAt() <= System.currentTimeMillis()) {
            map.remove(key);
            return null;
        }
        return e.value();
    }

    public synchronized void put(K key, V value, long ttlMs) {
        map.put(key, new Entry<>(value, System.currentTimeMillis() + ttlMs));
    }

    public synchronized void remove(K key) {
        map.remove(key);
    }
}
