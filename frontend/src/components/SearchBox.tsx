import React, { useState, useEffect, useRef, useCallback } from 'react';
import { getSuggestions, submitSearch, type SuggestionResponse } from '../services/api';

interface SearchBoxProps {
    userId: string;
}

const SearchBox: React.FC<SearchBoxProps> = ({ userId }) => {
    const [query, setQuery] = useState('');
    const [data, setData] = useState<SuggestionResponse>({ recentSearches: [], suggestions: [] });
    const [isLoading, setIsLoading] = useState(false);
    const [isOpen, setIsOpen] = useState(false);
    const [activeIndex, setActiveIndex] = useState(-1);
    const [isFocused, setIsFocused] = useState(false);
    
    const wrapperRef = useRef<HTMLDivElement>(null);
    const inputRef = useRef<HTMLInputElement>(null);

    // Calculate total items across both lists for keyboard navigation
    const allItems = [...data.recentSearches, ...data.suggestions];

    const fetchSuggestions = useCallback(async (q: string) => {
        setIsLoading(true);
        try {
            const results = await getSuggestions(q, userId);
            setData(results);
            
            // Only open if we have input OR if we have recent searches to show when empty
            const hasItems = results.recentSearches.length > 0 || results.suggestions.length > 0;
            if (document.activeElement === inputRef.current && hasItems) {
                setIsOpen(true);
            } else if (!hasItems) {
                setIsOpen(false);
            }
            setActiveIndex(-1);
        } catch (err) {
            console.error(err);
        } finally {
            setIsLoading(false);
        }
    }, [userId]);

    // Debounce logic
    useEffect(() => {
        const timeoutId = setTimeout(() => {
            fetchSuggestions(query);
        }, 200); // 200ms debounce

        return () => clearTimeout(timeoutId);
    }, [query, fetchSuggestions]);

    // Close dropdown on outside click
    useEffect(() => {
        function handleClickOutside(event: MouseEvent) {
            if (wrapperRef.current && !wrapperRef.current.contains(event.target as Node)) {
                setIsOpen(false);
            }
        }
        document.addEventListener("mousedown", handleClickOutside);
        return () => document.removeEventListener("mousedown", handleClickOutside);
    }, [wrapperRef]);

    const handleSearch = async (searchQuery: string) => {
        if (!searchQuery.trim()) return;
        setIsOpen(false);
        setQuery(searchQuery);
        inputRef.current?.blur();
        
        try {
            await submitSearch(searchQuery, userId);
            // Refresh suggestions to immediately reflect the new recent search
            fetchSuggestions(''); 
            alert(`Searched for: ${searchQuery}`);
        } catch {
            console.error('Search failed');
        }
    };

    const handleKeyDown = (e: React.KeyboardEvent) => {
        if (e.key === 'Enter') {
            e.preventDefault();
            if (isOpen && activeIndex >= 0 && activeIndex < allItems.length) {
                handleSearch(allItems[activeIndex]);
            } else {
                handleSearch(query);
            }
            return;
        }

        if (!isOpen) return;

        if (e.key === 'ArrowDown') {
            e.preventDefault();
            setActiveIndex(prev => (prev < allItems.length - 1 ? prev + 1 : prev));
        } else if (e.key === 'ArrowUp') {
            e.preventDefault();
            setActiveIndex(prev => (prev > 0 ? prev - 1 : -1));
        } else if (e.key === 'Escape') {
            setIsOpen(false);
        }
    };

    return (
        <div className="relative w-full z-50" ref={wrapperRef}>
            <div className={`relative flex items-center w-full bg-neutral-900 border transition-all duration-500 rounded-full overflow-hidden ${isFocused ? 'border-neutral-500 shadow-[0_0_20px_rgba(255,255,255,0.15)]' : 'border-neutral-800'}`}>
                
                {/* Futuristic Scanning Laser Effect */}
                {isFocused && (
                    <div className="absolute bottom-0 left-0 h-[1px] w-full overflow-hidden">
                        <div className="w-1/2 h-full bg-gradient-to-r from-transparent via-white to-transparent animate-scan"></div>
                    </div>
                )}

                <div className="pl-6 pr-4 flex items-center justify-center">
                    {isLoading ? (
                        <div className="w-5 h-5 border-2 border-neutral-600 border-t-white rounded-full animate-spin"></div>
                    ) : (
                        <svg className={`w-5 h-5 transition-all duration-500 ${isFocused ? 'text-white drop-shadow-[0_0_8px_rgba(255,255,255,0.8)]' : 'text-neutral-500'}`} fill="none" viewBox="0 0 24 24" stroke="currentColor">
                            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
                        </svg>
                    )}
                </div>

                <input
                    ref={inputRef}
                    type="text"
                    value={query}
                    onChange={(e) => {
                        setQuery(e.target.value);
                        setIsOpen(true);
                    }}
                    onKeyDown={handleKeyDown}
                    onFocus={() => {
                        setIsFocused(true);
                        if (allItems.length > 0) setIsOpen(true); 
                        else fetchSuggestions(query);
                    }}
                    onBlur={() => setTimeout(() => setIsFocused(false), 200)}
                    placeholder="Search the universe..."
                    className={`w-full bg-transparent text-white placeholder-neutral-600 outline-none py-4 text-lg transition-all duration-300 ${isFocused ? 'drop-shadow-[0_0_5px_rgba(255,255,255,0.3)]' : ''}`}
                    autoComplete="off"
                    spellCheck="false"
                />

                {/* Loading Spinner */}
                {isLoading && (
                    <div className="pr-4">
                        <div className="w-5 h-5 border-2 border-neutral-600 border-t-white rounded-full animate-spin"></div>
                    </div>
                )}
            </div>
            
            {/* Dropdown Menu */}
            {isOpen && (
                <div className="absolute top-full left-0 right-0 mt-4 bg-neutral-900/80 backdrop-blur-xl border border-neutral-800 rounded-2xl overflow-hidden shadow-[0_10px_40px_rgba(0,0,0,0.8)] z-50 animate-in fade-in slide-in-from-top-4 duration-500">
                    <div className="max-h-[60vh] overflow-y-auto custom-scrollbar">
                    
                    {/* Recent Searches Section */}
                    {data.recentSearches.length > 0 && (
                        <div className="py-2">
                            {!query && (
                                <div className="px-4 py-2 text-xs font-semibold text-neutral-500 uppercase tracking-wider flex items-center justify-between">
                                    <span>Recent Searches</span>
                                    <span className="bg-neutral-800 text-neutral-400 px-2 py-0.5 rounded-full text-[10px]">{data.recentSearches.length}</span>
                                </div>
                            )}
                            <ul>
                                {data.recentSearches.map((item, index) => {
                                    const isActive = index === activeIndex;
                                    return (
                                        <li
                                            key={`recent-${index}`}
                                            className={`px-5 py-3 cursor-pointer flex items-center gap-3 transition-colors animate-in slide-in-from-bottom-2 fade-in fill-mode-both duration-300 ${isActive ? 'bg-neutral-800' : 'hover:bg-neutral-800/50'}`}
                                            style={{ animationDelay: `${index * 50}ms` }}
                                            onClick={() => handleSearch(item)}
                                            onMouseEnter={() => setActiveIndex(index)}
                                        >
                                            <svg className="text-neutral-400" xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                                                <circle cx="12" cy="12" r="10"></circle>
                                                <polyline points="12 6 12 12 16 14"></polyline>
                                            </svg>
                                            <span className={`${isActive ? 'text-white' : 'text-purple-300'}`}>{item}</span>
                                        </li>
                                    );
                                })}
                            </ul>
                        </div>
                    )}

                    {/* Divider if both sections exist */}
                    {data.recentSearches.length > 0 && data.suggestions.length > 0 && (
                        <div className="h-[1px] bg-neutral-800 w-full"></div>
                    )}

                    {/* Global Suggestions Section */}
                    {data.suggestions.length > 0 && (
                        <div className="py-2">
                            <ul>
                                {data.suggestions.map((item, index) => {
                                    const actualIndex = data.recentSearches.length + index;
                                    const isActive = actualIndex === activeIndex;
                                    
                                    // Highlight matching prefix if user typed something
                                    const matchIndex = item.toLowerCase().indexOf(query.toLowerCase());
                                    
                                    return (
                                        <li
                                            key={`suggest-${index}`}
                                            className={`px-5 py-3 cursor-pointer flex items-center gap-3 transition-colors animate-in slide-in-from-bottom-2 fade-in fill-mode-both duration-300 ${isActive ? 'bg-neutral-800' : 'hover:bg-neutral-800/50'}`}
                                            style={{ animationDelay: `${actualIndex * 50}ms` }}
                                            onClick={() => handleSearch(item)}
                                            onMouseEnter={() => setActiveIndex(actualIndex)}
                                        >
                                            <svg className="text-neutral-500" xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                                                <circle cx="11" cy="11" r="8"></circle>
                                                <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
                                            </svg>
                                            <span className={`${isActive ? 'text-white' : 'text-neutral-300'}`}>
                                                {query && matchIndex >= 0 ? (
                                                    <>
                                                        <span className="font-semibold text-white">
                                                            {item.substring(0, matchIndex + query.length)}
                                                        </span>
                                                        {item.substring(matchIndex + query.length)}
                                                    </>
                                                ) : (
                                                    item
                                                )}
                                            </span>
                                        </li>
                                    );
                                })}
                            </ul>
                        </div>
                    )}
                    </div>
                </div>
            )}
        </div>
    );
};

export default SearchBox;
