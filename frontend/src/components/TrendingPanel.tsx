import React, { useState, useEffect } from 'react';
import { getTrending, type TrendingItem } from '../services/api';

interface TrendingPanelProps {
    onSearch: (query: string) => void;
}

const TrendingPanel: React.FC<TrendingPanelProps> = ({ onSearch }) => {
    const [trending, setTrending] = useState<TrendingItem[]>([]);
    const [isLoading, setIsLoading] = useState(true);

    useEffect(() => {
        const fetchTrending = async () => {
            try {
                const results = await getTrending();
                setTrending(results);
            } catch {
                console.error("Failed to load trending searches");
            } finally {
                setIsLoading(false);
            }
        };

        fetchTrending();
        
        // Refresh every 2 seconds for real-time trending updates
        const interval = setInterval(fetchTrending, 2000);
        return () => clearInterval(interval);
    }, []);

    if (isLoading) {
        return (
            <div className="mt-8 flex flex-col items-center gap-4 animate-pulse">
                <div className="h-4 w-32 bg-neutral-800 rounded"></div>
                <div className="flex flex-wrap justify-center gap-2">
                    {[1, 2, 3, 4, 5].map(i => (
                        <div key={i} className="h-8 w-24 bg-neutral-800 rounded-full"></div>
                    ))}
                </div>
            </div>
        );
    }

    if (trending.length === 0) {
        return null;
    }

    return (
        <div className="mt-8">
            <div className="flex items-center justify-center gap-2 mb-4 text-neutral-400">
                <svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <polyline points="23 6 13.5 15.5 8.5 10.5 1 18"></polyline>
                    <polyline points="17 6 23 6 23 12"></polyline>
                </svg>
                <h3 className="text-sm font-semibold tracking-wider uppercase">Trending Searches</h3>
            </div>
            
            <div className="flex flex-col gap-1 w-full max-w-md mx-auto">
                {trending.map((item, index) => (
                    <li 
                        key={index}
                        onClick={() => onSearch(item.term)}
                        className="group flex items-center justify-between p-3 rounded-xl cursor-pointer hover:bg-neutral-800 transition-colors animate-in slide-in-from-bottom-2 fade-in duration-500 fill-mode-both"
                        style={{ animationDelay: `${index * 50}ms` }}
                    >
                        <div className="flex items-center gap-4">
                            <span className="text-neutral-600 font-mono text-sm w-4">{index + 1}</span>
                            <span className="text-neutral-300 font-medium group-hover:text-white transition-colors">{item.term}</span>
                        </div>
                        <div className="flex items-center gap-3">
                            <span className="text-xs font-mono text-neutral-500 bg-neutral-800 px-2 py-1 rounded-md">{item.count} searches</span>
                            <svg className="w-4 h-4 text-neutral-600 group-hover:text-white transition-colors" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M13 7l5 5m0 0l-5 5m5-5H6" />
                            </svg>
                        </div>
                    </li>
                ))}
            </div>
        </div>
    );
};

export default TrendingPanel;
