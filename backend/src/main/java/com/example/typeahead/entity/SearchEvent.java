package com.example.typeahead.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/*
PURPOSE:
JPA Entity representing an individual search event — a record that user X searched for query Y
at time Z. This is stored in the search_events table in PostgreSQL.

WHY THIS EXISTS:
Enables personalized recent searches. When a user types a prefix, the system can look up their
past searches to give them contextually relevant results. For example, if user 123 previously
searched "samsung s25", typing "sam" will show "samsung s25" as a recent search with priority.

ALTERNATIVES CONSIDERED:
1. Store recent searches ONLY in Redis Sorted Sets:
   - Pro: Faster reads, no DB query needed.
   - Con: Data is lost if Redis restarts. For a university assignment, showing PostgreSQL as the
     "source of truth" with Redis as a cache demonstrates stronger HLD understanding.

2. Store in a users table with a JSON column:
   - Pro: Simpler schema.
   - Con: Harder to query by prefix, harder to enforce limits, poor relational design.

TRADEOFFS:
Having a separate search_events table means more rows over time (one per search event).
In production, we'd partition this table by timestamp or archive old data. For this assignment
scale, it's perfectly fine and demonstrates good schema normalization.
*/
@Entity
@Table(name = "search_events", indexes = {
    @Index(name = "idx_search_events_user_id", columnList = "userId"),
    @Index(name = "idx_search_events_user_query", columnList = "userId, query")
})
public class SearchEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*
    DESIGN NOTE:
    Using String for userId instead of a foreign key to a users table.
    This keeps the system stateless — no user registration is required.
    The frontend generates a UUID and stores it in localStorage.
    */
    @Column(nullable = false)
    private String userId;

    @Column(nullable = false)
    private String query;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    public SearchEvent() {}

    public SearchEvent(String userId, String query) {
        this.userId = userId;
        this.query = query;
        this.timestamp = LocalDateTime.now();
    }

    // Getters and Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}
