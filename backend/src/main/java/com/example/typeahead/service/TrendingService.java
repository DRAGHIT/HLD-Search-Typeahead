package com.example.typeahead.service;

import com.example.typeahead.entity.SearchTerm;
import com.example.typeahead.repository.SearchTermRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/*
PURPOSE:
Calculates the trending score for search terms using a time-decay algorithm and resets
recent counts for the next rolling window.

WHY THIS EXISTS:
Satisfies the requirement to compute trending scores that balance all-time popularity
with recent activity. Uses the formula:
  trending_score = (total_count × 0.7) + (recent_count × 0.3) × decay_factor

The decay_factor ensures that terms which haven't been searched recently gradually
lose their trending status, allowing new trends to surface.

ALTERNATIVES CONSIDERED:
1. Computing scores on-the-fly during read queries: Too slow — would add ~20ms to every
   suggestion request due to complex aggregation.
2. Using Redis ZSETs entirely for score calculation: Complex to orchestrate the
   popularity/recency split across distributed data.
3. Real-time streaming (e.g., Kafka Streams): Industry standard but prohibited and overkill.

TRADEOFFS:
Trending scores are only updated periodically (every 60 seconds), so "trending" is slightly
delayed. This is acceptable because:
1. Users don't expect instant trending updates (even Twitter/X updates trending every few minutes).
2. Batch computation is much more efficient than real-time per-event computation.
*/
@Service
public class TrendingService {

    private final SearchTermRepository repository;

    /*
    DESIGN NOTE:
    Lambda (λ) controls how fast old searches decay.
    λ = 0.01 means:
      - 1 hour old  → decay factor ≈ 0.99 (almost full weight)
      - 24 hours old → decay factor ≈ 0.79 (still significant)
      - 1 week old   → decay factor ≈ 0.19 (mostly faded)
      - 1 month old  → decay factor ≈ 0.0007 (essentially zero)

    WHY THIS VALUE:
    Chosen to make the decay gentle enough that popular terms from yesterday still appear,
    but aggressive enough that week-old trends don't dominate.
    */
    private static final double DECAY_LAMBDA = 0.01;

    public TrendingService(SearchTermRepository repository) {
        this.repository = repository;
    }

    /*
    DESIGN NOTE:
    Runs every 60 seconds. For each search term:
    1. Computes the age in hours since last search.
    2. Applies exponential time decay: e^(-λ × age_hours)
    3. Calculates final trending score: (totalCount × 0.7) + (recentCount × 0.3) × decay
    4. Resets recentCount to 0 for the next rolling window.

    The formula is:
      adjusted_score = base_score × e^(-λ × age_in_hours)
    where:
      base_score = (total_count × 0.7) + (recent_count × 0.3)

    WHY THIS APPROACH:
    Exponential decay is the industry standard for trending algorithms because:
    1. It's mathematically smooth — no abrupt score changes.
    2. It's self-correcting — stale items naturally fade without manual cleanup.
    3. It preserves relative ordering among items of similar age.

    ALTERNATIVE APPROACHES:
    1. Simple window counting (count searches in last N minutes): Loses all-time popularity signal.
    2. Linear decay: Doesn't model real-world relevance curves well.
    3. Bayesian ranking (like Reddit's Wilson score): Better for vote-based systems, overkill here.
    */
    @Scheduled(fixedRate = 60000)
    @Transactional
    public void computeTrendingScores() {
        List<SearchTerm> terms = repository.findAll();
        LocalDateTime now = LocalDateTime.now();

        for (SearchTerm term : terms) {
            if (term.getRecentCount() > 0 || term.getTrendingScore() > 0) {
                // Calculate base score: 70% all-time popularity + 30% recent activity
                double baseScore = (term.getTotalCount() * 0.7) + (term.getRecentCount() * 0.3);

                // Apply time decay based on when the term was last searched
                double decayFactor = 1.0;
                if (term.getLastSearchedAt() != null) {
                    double ageInHours = Duration.between(term.getLastSearchedAt(), now).toMinutes() / 60.0;
                    decayFactor = Math.exp(-DECAY_LAMBDA * ageInHours);
                }

                double adjustedScore = baseScore * decayFactor;
                term.setTrendingScore(adjustedScore);

                // Reset recent count for the next rolling window
                term.setRecentCount(0);
                repository.save(term);
            }
        }
    }
}
