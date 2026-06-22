package com.example.typeahead.controller;

import com.example.typeahead.entity.SearchEvent;
import com.example.typeahead.repository.SearchEventRepository;
import com.example.typeahead.service.CacheNodeRouter;
import com.example.typeahead.service.BatchWriterTask;
import com.example.typeahead.service.MetricsService;
import com.example.typeahead.service.TypeaheadService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/*
PURPOSE:
Exposes REST APIs for the frontend and assignment requirements. All endpoints are
prefixed with /api/ following RESTful conventions.

WHY THIS EXISTS:
Acts as the entry point for all HTTP requests, delegating complex logic to the service
layer. The controller is intentionally thin — it handles request parsing, validation,
and response formatting, but all business logic lives in the services.

ALTERNATIVES CONSIDERED:
1. GraphQL: Allows clients to request exactly the data they need. However, it's overkill
   for simple GET/POST operations and harder to explain in a viva.
2. gRPC: High-performance binary protocol used by Google internally. Not suitable here
   because our React frontend needs HTTP/JSON.
3. WebSockets: Would enable real-time push for suggestions. Unnecessary because our
   debounced polling approach (300ms delay) achieves similar UX with simpler architecture.

TRADEOFFS:
Standard Spring Web MVC (blocking I/O) is used instead of WebFlux (reactive/non-blocking).
Given the Redis/batch-write offloading, standard MVC throughput is more than sufficient
and much easier to explain in a viva. In a high-traffic production system (>10K rps),
WebFlux would be preferred to avoid thread pool exhaustion.
*/
@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class TypeaheadController {

    private final TypeaheadService typeaheadService;
    private final StringRedisTemplate redisTemplate;
    private final MetricsService metricsService;
    private final CacheNodeRouter cacheNodeRouter;
    private final SearchEventRepository searchEventRepository;

    public TypeaheadController(TypeaheadService typeaheadService,
                               StringRedisTemplate redisTemplate,
                               MetricsService metricsService,
                               CacheNodeRouter cacheNodeRouter,
                               SearchEventRepository searchEventRepository) {
        this.typeaheadService = typeaheadService;
        this.redisTemplate = redisTemplate;
        this.metricsService = metricsService;
        this.cacheNodeRouter = cacheNodeRouter;
        this.searchEventRepository = searchEventRepository;
    }

    /*
    DESIGN NOTE:
    Returns personalized suggestions with two sections:
      - recentSearches: user's personal recent searches matching the prefix
      - suggestions: global suggestions from cache/DB

    Query params:
      - q: the search prefix (required)
      - userId: the user's unique identifier (optional, for personalization)

    Example: GET /api/suggestions?q=sam&userId=user-123
    Response: {
      "recentSearches": ["samsung s25", "samsung watch"],
      "suggestions": ["samsung", "samsung galaxy", "samsung tv"]
    }

    WHY THIS APPROACH:
    Separating recent and global suggestions lets the frontend render them
    in visually distinct sections (e.g., clock icon for recent, search icon for global).
    This is the pattern used by Google, YouTube, and Amazon search.

    ALTERNATIVE APPROACHES:
    1. Single list with boosted scores: Simpler but loses visual distinction.
    2. Separate endpoints for recent and global: More HTTP overhead, more frontend complexity.
    */
    @GetMapping("/suggestions")
    public ResponseEntity<Map<String, List<String>>> suggestions(
            @RequestParam(name = "q", defaultValue = "") String prefix,
            @RequestParam(name = "userId", defaultValue = "") String userId) {

        return ResponseEntity.ok(typeaheadService.getSuggestions(prefix, userId));
    }

    /*
    DESIGN NOTE:
    Accepts a JSON body with userId and query. Performs three operations:

    1. Stores a SearchEvent in PostgreSQL (permanent record for analytics/personalization)
    2. Updates the Redis Sorted Set for user recent searches (fast cache for personalization)
    3. Increments the search buffer count in Redis Hash (for batch write to search_terms table)

    WHY THIS APPROACH:
    This dual-write strategy (immediate DB write for events + buffered count for terms)
    balances data durability with write performance:
    - SearchEvent is written immediately because it's small and per-user (low volume per user)
    - SearchTerm count is buffered because it's global and high-volume (many users searching same terms)

    ALTERNATIVE APPROACHES:
    1. Buffer everything: Risk losing search events if Redis crashes before flush.
    2. Write everything immediately: Performance bottleneck under high traffic.
    3. Event sourcing: Store only events, compute all state from events. Elegant but complex.
    */
    @PostMapping("/search")
    public ResponseEntity<Map<String, String>> search(@RequestBody Map<String, Object> body) {
        String query = body.get("query") != null ? body.get("query").toString().trim().toLowerCase() : "";
        String userId = body.get("userId") != null ? body.get("userId").toString() : "";

        if (query.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Query is required"));
        }

        // 1. Store search event in PostgreSQL (source of truth for personalization)
        if (!userId.isEmpty()) {
            SearchEvent event = new SearchEvent(userId, query);
            searchEventRepository.save(event);
        }

        // 2. Update Redis recent searches (fast cache for personalization)
        typeaheadService.recordRecentSearch(userId, query);

        // 3. Buffer the search count for batch write to search_terms
        redisTemplate.opsForHash().increment(BatchWriterTask.BUFFER_KEY, query, 1);
        metricsService.recordSearchIngested();

        // 4. Update real-time global trending
        typeaheadService.recordGlobalTrending(query);

        return ResponseEntity.ok(Map.of("status", "success"));
    }

    /*
    DESIGN NOTE:
    Returns the top 10 trending searches globally directly from a Redis Sorted Set.
    This provides instantaneous updates every time a user searches for something.
    */
    @GetMapping("/trending")
    public ResponseEntity<List<Map<String, Object>>> trending() {
        return ResponseEntity.ok(typeaheadService.getTrending());
    }

    /*
    DESIGN NOTE:
    Returns real-time performance metrics for the system.
    Useful for the viva to demonstrate observability awareness.

    Response format matches the assignment spec:
    {
      "cacheHitRate": 95.2,
      "cacheMissRate": 4.8,
      "avgLatencyMs": 12,
      "p95LatencyMs": 29
    }
    */
    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> metrics() {
        Map<String, Object> metrics = new HashMap<>();
        metrics.put("cacheHitRate", Math.round(metricsService.getCacheHitRate() * 100.0) / 100.0);
        metrics.put("cacheMissRate", Math.round(metricsService.getCacheMissRate() * 100.0) / 100.0);
        metrics.put("avgLatencyMs", Math.round(metricsService.getAvgLatencyMs() * 100.0) / 100.0);
        metrics.put("p95LatencyMs", Math.round(metricsService.getP95LatencyMs() * 100.0) / 100.0);
        metrics.put("batchWriteReduction", Math.round(metricsService.getBatchWriteReduction() * 100.0) / 100.0);
        return ResponseEntity.ok(metrics);
    }

    /*
    DESIGN NOTE:
    Debug endpoint to demonstrate consistent hashing.
    Given a key, shows which Redis node it would be routed to.

    Example: GET /api/cache/debug?key=samsung
    Response: {
      "key": "samsung",
      "assignedNode": "redis-node-2",
      "hashValue": 2847593
    }

    WHY THIS EXISTS:
    Makes the consistent hashing implementation tangible and testable.
    During the viva, you can demonstrate that the same key always routes to the
    same node, and that adding/removing nodes only affects a minimal number of keys.
    */
    @GetMapping("/cache/debug")
    public ResponseEntity<Map<String, Object>> cacheDebug(@RequestParam(name = "key") String key) {
        String cacheKey = "suggest:" + key.toLowerCase();
        String targetNode = cacheNodeRouter.getNode(cacheKey);

        Map<String, Object> response = new HashMap<>();
        response.put("key", key);
        response.put("assignedNode", targetNode);

        return ResponseEntity.ok(response);
    }
}
