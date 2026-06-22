# Enterprise Search Typeahead System

A highly scalable, low-latency Search Typeahead System designed with enterprise-grade architecture. This project demonstrates core High-Level Design (HLD) principles including caching, distributed systems, personalization, and recency-based ranking.

## Project Overview

This system mimics the search experience of major platforms like Google, Amazon, and YouTube. It provides:
1. **Low-Latency Typeahead**: Sub-millisecond prefix matching powered by Redis.
2. **Personalized Recent Searches**: User-specific search history using Redis Sorted Sets.
3. **Recency-Based Ranking**: Time decay algorithm ensuring fresh trends surface naturally.
4. **Cache Aside Pattern**: Lazy-loading caching strategy with PostgreSQL as the durable source of truth.
5. **Micro-Batching**: High-throughput writes aggregated in Redis and flushed periodically to PostgreSQL.
6. **Consistent Hashing**: Simulated distributed cache routing across multiple virtual nodes.

## Technology Stack

* **Frontend**: React, TypeScript, TailwindCSS v4 (Premium Black/White UI)
* **Backend**: Java 21, Spring Boot 3, REST APIs
* **Caching Layer**: Redis (3 instances)
* **Database**: PostgreSQL 15
* **Infrastructure**: Docker, Docker Compose

## How to Setup

1. **Prerequisites**: Ensure you have [Docker](https://www.docker.com/products/docker-desktop/) and Docker Compose installed on your system.

2. **Start the Infrastructure**: 
   Open your terminal in the root directory of this project and run:
   ```bash
   docker-compose up -d --build
   ```
   *This command will build the frontend, backend, and pull the necessary Redis and PostgreSQL images.*

3. **Verify the Deployment**:
   Wait for all containers to reach a healthy state. You can check this by running:
   ```bash
   docker ps
   ```

4. **Access the Application**:
   * **Frontend UI**: [http://localhost:5173](http://localhost:5173)
   * **Backend API**: [http://localhost:8080/api/metrics](http://localhost:8080/api/metrics)

*Note: The database starts completely empty by design. The system will organically learn and suggest queries as you search.*

## Core Architecture

The architecture relies entirely on **Redis** for speed and **PostgreSQL** for durability. 

When a user types "sam":
1. The frontend calls `GET /api/suggestions?q=sam&userId=123`.
2. The backend looks up the user's recent searches in a Redis Sorted Set (`recent:user:123`).
3. The backend checks the global suggestion cache in Redis (`suggest:sam`).
4. If there's a cache miss, it queries PostgreSQL with a recency-weighted ranking formula.
5. The merged results are returned to the frontend.

When a user submits a search:
1. The frontend calls `POST /api/search`.
2. The backend immediately saves the `SearchEvent` in PostgreSQL for personalization.
3. It updates the user's recent searches in Redis.
4. It increments a buffer count in Redis. A background task (`BatchWriterTask`) flushes these aggregated counts to the `search_terms` table every 30 seconds.
