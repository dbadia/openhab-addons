package org.openhab.binding.panamaxfurman.internal.util;

import java.util.LinkedHashMap;
import java.util.Map;

public class EvictingQueue<K, V> extends LinkedHashMap<K, V> {
    private static final long serialVersionUID = 7499624698517766887L;
    private int fixedSize;

    public EvictingQueue(int fixedSize) {
        this.fixedSize = fixedSize;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
        return this.size() > fixedSize;
    }
}
