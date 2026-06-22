package com.example.typeahead.service;

import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.SortedMap;
import java.util.TreeMap;

/*
PURPOSE:
Implements a Consistent Hashing ring to distribute cache keys across multiple virtual Redis nodes.

WHY THIS EXISTS:
In a distributed caching system, we need to know which node holds which key. Consistent hashing
minimizes the number of keys that need to be remapped when a node is added or removed, preventing
cache stampedes.

ALTERNATIVES CONSIDERED:
Modulo hashing (hash(key) % N): Rejected because changing N (adding/removing a node) changes the
location of almost all keys, defeating the purpose of a cache during scaling events.

TRADEOFFS:
Slightly more computationally expensive than modulo hashing due to MD5 hashing and TreeMap lookups (O(log N)).
However, the benefits during node failure/scaling far outweigh this micro-latency.
*/
@Service
public class CacheNodeRouter {

    private final SortedMap<Long, String> ring = new TreeMap<>();
    private static final int VIRTUAL_NODES = 100;

    public CacheNodeRouter() {
        // Initialize with simulated nodes
        addNode("redis-node-1");
        addNode("redis-node-2");
        addNode("redis-node-3");
    }

    /*
    DESIGN NOTE:
    Adds a physical node to the ring by creating multiple virtual nodes.
    This ensures an even distribution of keys across the hash space.
    */
    private void addNode(String nodeName) {
        for (int i = 0; i < VIRTUAL_NODES; i++) {
            long hash = generateHash(nodeName + "-vnode-" + i);
            ring.put(hash, nodeName);
        }
    }

    /*
    DESIGN NOTE:
    Finds the correct node for a given key by hashing the key and walking the ring clockwise
    (using TreeMap.tailMap) to find the next available virtual node.
    */
    public String getNode(String key) {
        if (ring.isEmpty()) {
            return null;
        }

        long hash = generateHash(key);
        if (!ring.containsKey(hash)) {
            SortedMap<Long, String> tailMap = ring.tailMap(hash);
            hash = tailMap.isEmpty() ? ring.firstKey() : tailMap.firstKey();
        }
        return ring.get(hash);
    }

    private long generateHash(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            md.update(key.getBytes());
            byte[] digest = md.digest();
            return ((long) (digest[3] & 0xFF) << 24) |
                   ((long) (digest[2] & 0xFF) << 16) |
                   ((long) (digest[1] & 0xFF) << 8) |
                   ((long) (digest[0] & 0xFF));
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("MD5 not supported", e);
        }
    }
}
