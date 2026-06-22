export interface SuggestionResponse {
    recentSearches: string[];
    suggestions: string[];
}

export interface MetricsResponse {
    cacheHitRate: number;
    cacheMissRate: number;
    avgLatencyMs: number;
    p95LatencyMs: number;
    batchWriteReduction: number;
}

export interface TrendingItem {
    term: string;
    count: number;
}

const API_BASE_URL = 'http://localhost:8080/api';

export const getSuggestions = async (prefix: string, userId: string): Promise<SuggestionResponse> => {
    if (!prefix.trim()) return { recentSearches: [], suggestions: [] };
    try {
        const response = await fetch(`${API_BASE_URL}/suggestions?q=${encodeURIComponent(prefix)}&userId=${encodeURIComponent(userId)}`);
        if (!response.ok) throw new Error('Network response was not ok');
        return await response.json();
    } catch (error) {
        console.error("Error fetching suggestions:", error);
        throw error;
    }
};

export const submitSearch = async (query: string, userId: string): Promise<void> => {
    if (!query.trim()) return;
    try {
        await fetch(`${API_BASE_URL}/search`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({ query, userId }),
        });
    } catch (error) {
        console.error("Error submitting search:", error);
        throw error;
    }
};

export const getTrending = async (): Promise<TrendingItem[]> => {
    try {
        const response = await fetch(`${API_BASE_URL}/trending`);
        if (!response.ok) throw new Error('Network response was not ok');
        return await response.json();
    } catch (error) {
        console.error("Error fetching trending searches:", error);
        throw error;
    }
};

export const getMetrics = async (): Promise<MetricsResponse> => {
    try {
        const response = await fetch(`${API_BASE_URL}/metrics`);
        if (!response.ok) throw new Error('Network response was not ok');
        return await response.json();
    } catch (error) {
        console.error("Error fetching metrics:", error);
        throw error;
    }
};
