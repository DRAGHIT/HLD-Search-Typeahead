import { useEffect, useState } from 'react';
import SearchBox from './components/SearchBox';
import TrendingPanel from './components/TrendingPanel';
import SystemMetrics from './components/SystemMetrics';
import './index.css';

function BootSequence({ onComplete }: { onComplete: () => void }) {
  const [progress, setProgress] = useState(0);

  useEffect(() => {
    const interval = setInterval(() => {
      setProgress(p => {
        if (p >= 100) {
          clearInterval(interval);
          setTimeout(onComplete, 400); // Wait a bit at 100%
          return 100;
        }
        return p + Math.floor(Math.random() * 20) + 5;
      });
    }, 150);
    return () => clearInterval(interval);
  }, [onComplete]);

  return (
    <div className="fixed inset-0 z-[100] bg-black flex flex-col items-center justify-center transition-opacity duration-500">
      <div className="w-64 max-w-full px-6 flex flex-col gap-4 animate-in fade-in duration-1000">
        <div className="flex justify-between text-[10px] uppercase tracking-widest text-neutral-500 font-mono">
          <span>Typeahead OS Loading</span>
          <span>{Math.min(progress, 100)}%</span>
        </div>
        <div className="h-0.5 w-full bg-neutral-900 rounded-full overflow-hidden">
          <div 
            className="h-full bg-white transition-all duration-100 ease-out"
            style={{ width: `${Math.min(progress, 100)}%` }}
          />
        </div>
      </div>
    </div>
  );
}

function App() {
  const [userId] = useState(() => {
    // Generate a simple random user ID and store it in localStorage for this session
    let uid = localStorage.getItem('demo_user_id');
    if (!uid) {
      uid = 'user-' + Math.random().toString(36).substring(2, 9);
      localStorage.setItem('demo_user_id', uid);
    }
    return uid;
  });

  const [isBooting, setIsBooting] = useState(true);

  return (
    <>
      {isBooting && <BootSequence onComplete={() => setIsBooting(false)} />}
      
      <div className={`min-h-screen bg-black text-neutral-100 font-sans selection:bg-white selection:text-black transition-opacity duration-1000 ease-in-out ${isBooting ? 'opacity-0' : 'opacity-100'}`}>
        <div className="w-full max-w-2xl flex flex-col gap-8 mx-auto pt-[15vh] px-4">
          
          <header className="text-center space-y-3">
            <h1 className="text-4xl md:text-5xl font-bold tracking-tight">
              Search<span className="text-neutral-500">System</span>
            </h1>
            <p className="text-neutral-400 text-lg">
              Lightning-fast typeahead with personalized recency ranking.
            </p>
          </header>
          
          <main className="flex flex-col gap-10">
            {userId ? (
              <SearchBox userId={userId} />
            ) : (
              <div className="h-16 flex items-center justify-center border border-neutral-800 rounded-full">
                <span className="text-neutral-500">Initializing system...</span>
              </div>
            )}
            
            <TrendingPanel onSearch={(query) => {
              // A real app would navigate to a search results page here.
              // For this demo, we just trigger an alert.
              alert(`Navigating to search results for: ${query}`);
            }} />
          </main>

        </div>
        
        <SystemMetrics />
      </div>
    </>
  );
}

export default App;
