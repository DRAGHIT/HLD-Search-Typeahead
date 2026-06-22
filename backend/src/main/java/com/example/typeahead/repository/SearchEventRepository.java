package com.example.typeahead.repository;

import com.example.typeahead.entity.SearchEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/*
PURPOSE:
Spring Data JPA Repository for the SearchEvent entity. Provides methods to query
a user's search history for personalization.

WHY THIS EXISTS:
Enables the "Recent Searches" feature. When user 123 types "sam", this repository
can quickly find their past searches like "samsung s25", "samsung watch", etc.

ALTERNATIVES CONSIDERED:
Querying Redis Sorted Sets only: Faster, but Redis data is ephemeral. If Redis restarts,
all recent search history would be lost. PostgreSQL serves as the durable source of truth,
while Redis acts as a fast cache layer on top.

TRADEOFFS:
Database queries for recent searches add ~5-10ms latency compared to pure Redis lookups.
However, this only occurs on a cache miss. The Redis Sorted Set (recent:user:{userId}) is
the primary path and is populated when a search is submitted.
*/
@Repository
public interface SearchEventRepository extends JpaRepository<SearchEvent, Long> {

    /*
    DESIGN NOTE:
    Returns DISTINCT queries for a given user that match the typed prefix.
    Ordered by most recent timestamp first, limited to 5 results.

    WHY THIS APPROACH:
    DISTINCT ensures "samsung s25" appears only once even if searched multiple times.
    LIMIT 5 keeps the recent section small and focused — users don't need to see 50
    old searches, just their most relevant recent ones.

    ALTERNATIVE APPROACHES:
    1. Use GROUP BY with MAX(timestamp): More SQL-standard but same result for this use case.
    2. Use a window function (ROW_NUMBER): Overkill for this simple query.
    */
    @Query(value = "SELECT DISTINCT se.query FROM search_events se " +
                   "WHERE se.user_id = :userId AND se.query LIKE :prefix% " +
                   "ORDER BY MAX(se.timestamp) OVER (PARTITION BY se.query) DESC " +
                   "LIMIT 10", nativeQuery = true)
    List<String> findRecentByUserIdAndPrefix(@Param("userId") String userId,
                                              @Param("prefix") String prefix);

    /*
    DESIGN NOTE:
    Returns ALL recent searches for a user (not filtered by prefix).
    Used when the search box is focused but empty — shows the user's full recent history.
    */
    @Query(value = "SELECT DISTINCT se.query FROM search_events se " +
                   "WHERE se.user_id = :userId " +
                   "ORDER BY MAX(se.timestamp) OVER (PARTITION BY se.query) DESC " +
                   "LIMIT 10", nativeQuery = true)
    List<String> findRecentByUserId(@Param("userId") String userId);
}
