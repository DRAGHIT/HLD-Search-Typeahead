package com.example.typeahead.service;

import com.example.typeahead.entity.SearchTerm;
import com.example.typeahead.repository.SearchTermRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/*
PURPOSE:
Periodically flushes the Redis search aggregation buffer to PostgreSQL.
Acts as a micro-batching layer that converts high-frequency individual search events
into efficient batch database writes.

WHY THIS EXISTS:
If every search event triggered an immediate database write, a traffic spike of 10,000
searches/second would overwhelm PostgreSQL with 10,000 INSERT/UPDATE queries per second.
Instead, this task aggregates counts in a Redis Hash (O(1) increment) and flushes them
to the database every 30 seconds in a single batch transaction.

ALTERNATIVES CONSIDERED:
1. Direct DB writes on every search: Simple but doesn't scale. Under load, PostgreSQL
   connection pool exhaustion would cause failures.
2. In-memory ConcurrentHashMap buffer: Works for single-node, but loses data on crash.
   Redis buffer survives application restarts.
3. Message queue (Kafka/RabbitMQ): Industry standard for decoupling, but prohibited by
   assignment constraints and adds infrastructure complexity.

TRADEOFFS:
- Data is eventually consistent: a search submitted at T=0 may not appear in trending
  scores until T=30 seconds. This is acceptable for typeahead.
- Requires a distributed lock (e.g., Redisson) if running multiple backend instances.
  Omitted here for simplicity since we have a single backend instance.
*/
@Service
public class BatchWriterTask {

    private final StringRedisTemplate redisTemplate;
    private final SearchTermRepository repository;
    private final MetricsService metricsService;

    /*
    DESIGN NOTE:
    Redis Hash key used as the aggregation buffer.
    Structure: { "iphone": "5", "samsung": "3", "macbook": "1" }
    Each value is the number of times that term was searched since the last flush.
    */
    public static final String BUFFER_KEY = "search_buffer:counts";

    public BatchWriterTask(StringRedisTemplate redisTemplate,
                           SearchTermRepository repository,
                           MetricsService metricsService) {
        this.redisTemplate = redisTemplate;
        this.repository = repository;
        this.metricsService = metricsService;
    }

    /*
    DESIGN NOTE:
    Runs every 30 seconds. Uses RENAME to atomically swap out the buffer.
    This ensures new search events are written to a fresh buffer while we
    process the old one — no events are lost during the flush.

    Flow:
    1. Check if BUFFER_KEY exists (avoid errors on empty buffer)
    2. RENAME BUFFER_KEY → BUFFER_KEY_processing (atomic swap)
    3. Read all entries from the processing key
    4. For each entry: find or create SearchTerm, update counts + lastSearchedAt
    5. Save all updates in a single @Transactional batch
    6. Delete the processing key

    WHY THIS APPROACH:
    The atomic RENAME ensures the buffer is never in an inconsistent state.
    New events go to the fresh BUFFER_KEY while old events are safely processed.

    ALTERNATIVE APPROACHES:
    1. GETDEL pattern: Not atomic with Hash operations in Redis.
    2. Lua script for atomic read-and-delete: More complex but viable.
    3. Double-buffering with a flag: Used in game engines, overkill here.
    */
    @Scheduled(fixedRate = 30000)
    @Transactional
    public void flushBufferToDb() {
        String processingKey = BUFFER_KEY + "_processing";

        Boolean renamed = false;
        if (Boolean.TRUE.equals(redisTemplate.hasKey(BUFFER_KEY))) {
            try {
                renamed = redisTemplate.renameIfAbsent(BUFFER_KEY, processingKey);
            } catch (Exception e) {
                // Key may have been deleted between hasKey and rename — safe to ignore
            }
        }

        if (Boolean.TRUE.equals(renamed)) {
            Map<Object, Object> counts = redisTemplate.opsForHash().entries(processingKey);

            if (!counts.isEmpty()) {
                int batchSize = 0;
                LocalDateTime now = LocalDateTime.now();

                for (Map.Entry<Object, Object> entry : counts.entrySet()) {
                    String term = (String) entry.getKey();
                    long count = Long.parseLong((String) entry.getValue());

                    SearchTerm searchTerm = repository.findById(term).orElse(new SearchTerm(term));
                    searchTerm.setTotalCount(searchTerm.getTotalCount() + count);
                    searchTerm.setRecentCount(searchTerm.getRecentCount() + count);
                    searchTerm.setLastSearchedAt(now);

                    repository.save(searchTerm);
                    batchSize++;
                }

                metricsService.recordDbBatchWrite(batchSize);
            }

            // Delete the processing key after successful flush
            redisTemplate.delete(processingKey);
        }
    }
}
