import React, { useState, useEffect } from 'react';
import { getMetrics, type MetricsResponse } from '../services/api';

const SystemMetrics: React.FC = () => {
    const [metrics, setMetrics] = useState<MetricsResponse | null>(null);

    useEffect(() => {
        const fetchMetrics = async () => {
            try {
                const data = await getMetrics();
                setMetrics(data);
            } catch {
                console.error("Failed to fetch metrics");
            }
        };

        fetchMetrics();
        // Poll every 3 seconds to show live updates during the viva
        const interval = setInterval(fetchMetrics, 3000);
        return () => clearInterval(interval);
    }, []);

    if (!metrics) return null;

    return (
        <div className="fixed bottom-0 left-0 w-full bg-neutral-900 border-t border-neutral-800 text-xs py-3 px-6 flex flex-wrap justify-center md:justify-between items-center gap-4 z-50">
            <div className="flex items-center gap-2">
                <span className="relative flex h-2 w-2">
                  <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-green-400 opacity-75"></span>
                  <span className="relative inline-flex rounded-full h-2 w-2 bg-green-500"></span>
                </span>
                <span className="text-neutral-400 uppercase tracking-widest font-semibold">System Live</span>
            </div>
            
            <div className="flex flex-wrap items-center gap-6 text-neutral-300">
                <div className="flex flex-col items-center md:items-start">
                    <span className="text-neutral-500 text-[10px] uppercase tracking-wider">Cache Hit Rate</span>
                    <span className="font-mono font-medium">{metrics.cacheHitRate.toFixed(1)}%</span>
                </div>
                <div className="flex flex-col items-center md:items-start">
                    <span className="text-neutral-500 text-[10px] uppercase tracking-wider">Avg Latency</span>
                    <span className="font-mono font-medium">{metrics.avgLatencyMs.toFixed(1)}ms</span>
                </div>
                <div className="flex flex-col items-center md:items-start">
                    <span className="text-neutral-500 text-[10px] uppercase tracking-wider">P95 Latency</span>
                    <span className="font-mono font-medium">{metrics.p95LatencyMs.toFixed(1)}ms</span>
                </div>
                <div className="flex flex-col items-center md:items-start">
                    <span className="text-neutral-500 text-[10px] uppercase tracking-wider">Batch Reduction</span>
                    <span className="font-mono font-medium text-green-400">{metrics.batchWriteReduction.toFixed(1)}%</span>
                </div>
            </div>
        </div>
    );
};

export default SystemMetrics;
