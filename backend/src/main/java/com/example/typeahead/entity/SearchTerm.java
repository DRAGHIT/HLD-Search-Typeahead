package com.example.typeahead.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/*
PURPOSE:
JPA Entity representing a search term and its various count metrics in the PostgreSQL database.

WHY THIS EXISTS:
Provides an object-oriented mapping to the relational database table, allowing Spring Data JPA
to automatically generate queries and manage data persistence. This is the "source of truth" for
all search term data — Redis acts only as a fast cache on top of this.

ALTERNATIVES CONSIDERED:
Using raw JDBC templates: Faster but requires writing boilerplate SQL for basic CRUD operations.
Since performance-critical reads are served by Redis, the slight overhead of JPA for batch writes
is acceptable.

TRADEOFFS:
JPA adds a layer of abstraction that can hide underlying SQL performance issues. However, it
significantly speeds up development time and schema management via Hibernate auto-DDL.
*/
@Entity
@Table(name = "search_terms")
public class SearchTerm {

    @Id
    private String term;

    @Column(name = "total_count")
    private long totalCount;

    @Column(name = "recent_count")
    private long recentCount;

    @Column(name = "trending_score")
    private double trendingScore;

    /*
    DESIGN NOTE:
    Tracks the last time this term was searched. Used in the recency-based ranking formula:
      score = (popularity × 0.6) + (recency × 0.3) + (userHistoryBoost × 0.1)
    The recency component uses time decay: base_score × e^(-λ × age_in_hours)

    WHY THIS APPROACH:
    Storing a timestamp is more flexible than storing a pre-computed recency score because
    it allows re-computation with different decay constants without data migration.
    */
    @Column(name = "last_searched_at")
    private LocalDateTime lastSearchedAt;

    public SearchTerm() {}

    public SearchTerm(String term) {
        this.term = term;
        this.totalCount = 0;
        this.recentCount = 0;
        this.trendingScore = 0.0;
        this.lastSearchedAt = LocalDateTime.now();
    }

    // Getters and Setters

    public String getTerm() {
        return term;
    }

    public void setTerm(String term) {
        this.term = term;
    }

    public long getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(long totalCount) {
        this.totalCount = totalCount;
    }

    public long getRecentCount() {
        return recentCount;
    }

    public void setRecentCount(long recentCount) {
        this.recentCount = recentCount;
    }

    public double getTrendingScore() {
        return trendingScore;
    }

    public void setTrendingScore(double trendingScore) {
        this.trendingScore = trendingScore;
    }

    public LocalDateTime getLastSearchedAt() {
        return lastSearchedAt;
    }

    public void setLastSearchedAt(LocalDateTime lastSearchedAt) {
        this.lastSearchedAt = lastSearchedAt;
    }
}
