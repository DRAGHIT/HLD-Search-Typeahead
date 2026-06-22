package com.example.typeahead.repository;

import com.example.typeahead.entity.SearchTerm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/*
PURPOSE:
Spring Data JPA Repository for performing database operations on the SearchTerm entity.

WHY THIS EXISTS:
Provides built-in CRUD operations and allows defining custom queries (like prefix matching
with recency-based ranking) without writing implementations manually.

ALTERNATIVES CONSIDERED:
Using Elasticsearch for prefix matching: Excellent for full-text search, but adds another
heavy infrastructure component. The assignment explicitly prohibits Elasticsearch.
Redis + PostgreSQL LIKE queries are sufficient for this scale.

TRADEOFFS:
PostgreSQL LIKE queries with a trailing wildcard can use B-tree indexes efficiently for
prefix matching. For very large datasets (millions of terms), a GIN/GiST trigram index
would be more performant, but is unnecessary at our scale.
*/
@Repository
public interface SearchTermRepository extends JpaRepository<SearchTerm, String> {

    /*
    DESIGN NOTE:
    Implements strict recency-based ranking for global suggestions.
    This ensures that the most recently searched terms globally always appear first,
    regardless of their all-time total count.
    
    WHY THIS APPROACH:
    The requirement specifies "Rank suggestions by recency (most recently searched first)".
    Sorting purely by `last_searched_at DESC` naturally fulfills this.
    */
    @Query(value = "SELECT s.term FROM search_terms s " +
                   "WHERE s.term LIKE :prefix% " +
                   "ORDER BY s.last_searched_at DESC NULLS LAST " +
                   "LIMIT 10", nativeQuery = true)
    List<String> findTopSuggestions(@Param("prefix") String prefix);

    /*
    DESIGN NOTE:
    Returns the top 10 most recently searched terms globally.
    Because the requirement states strict recency ranking, we sort purely by last_searched_at.
    */
    @Query(value = "SELECT s.term FROM search_terms s ORDER BY s.last_searched_at DESC NULLS LAST LIMIT 10",
           nativeQuery = true)
    List<String> findTrending();
}
