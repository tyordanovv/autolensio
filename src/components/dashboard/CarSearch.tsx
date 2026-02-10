import { useState, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { Search, ChevronRight, Car, Loader2 } from 'lucide-react';
import { Input } from '@/components/ui/input';
import { useCarGenerations } from '@/hooks/useDashboard';
import { CarGenerationDto } from '@/types/dashboard';
import { useTranslation } from 'react-i18next';

interface SearchResult {
  make: string;
  model: string;
  generation: CarGenerationDto;
}

const CarSearch = () => {
  const { t } = useTranslation();
  const [query, setQuery] = useState('');
  const [isFocused, setIsFocused] = useState(false);
  const { data: generations, isLoading } = useCarGenerations();
  const navigate = useNavigate();

  const results = useMemo(() => {
    if (!generations || query.length < 1) return [];
    const q = query.toLowerCase();
    const matches: SearchResult[] = [];

    for (const [make, models] of Object.entries(generations)) {
      for (const [model, gens] of Object.entries(models)) {
        for (const gen of gens) {
          const searchStr = `${make} ${model} ${gen.generation}`.toLowerCase();
          if (searchStr.includes(q)) {
            matches.push({ make, model, generation: gen });
          }
        }
        if (matches.length >= 20) break;
      }
      if (matches.length >= 20) break;
    }
    return matches;
  }, [generations, query]);

  const handleSelect = (result: SearchResult) => {
    setQuery('');
    setIsFocused(false);
    navigate(`/analytics/${encodeURIComponent(result.make)}/${encodeURIComponent(result.model)}/${encodeURIComponent(result.generation.generation)}`);
  };

  const yearLabel = (gen: CarGenerationDto) => {
    return `${gen.startYear}–${gen.endYear ?? t('common.present')}`;
  };

  return (
    <div className="relative w-full sm:max-w-md">
      <div className="relative">
        <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-muted-foreground" />
        <Input
          placeholder={t('carSearch.placeholder')}
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          onFocus={() => setIsFocused(true)}
          onBlur={() => setTimeout(() => setIsFocused(false), 200)}
          className="pl-9 input-automotive"
        />
        {isLoading && (
          <Loader2 className="absolute right-3 top-1/2 -translate-y-1/2 h-4 w-4 text-muted-foreground animate-spin" />
        )}
      </div>

      {isFocused && query.length >= 1 && (
        <div className="absolute z-50 mt-2 w-full rounded-lg border border-border bg-popover shadow-lg overflow-hidden">
          {results.length === 0 ? (
            <div className="p-4 text-sm text-muted-foreground text-center">
              {t('carSearch.noResults')}
            </div>
          ) : (
            <div className="max-h-72 overflow-y-auto">
              {results.map((r, i) => (
                <button
                  key={`${r.make}-${r.model}-${r.generation.generation}-${i}`}
                  onMouseDown={() => handleSelect(r)}
                  className="w-full flex items-center gap-3 px-4 py-3 text-left hover:bg-accent/10 transition-colors border-b border-border/50 last:border-0"
                >
                  <div className="w-8 h-8 rounded-lg bg-primary/10 flex items-center justify-center flex-shrink-0">
                    <Car className="w-4 h-4 text-primary" />
                  </div>
                  <div className="flex-1 min-w-0">
                    <p className="text-sm font-medium text-foreground truncate">
                      {r.make} {r.model}
                    </p>
                    <p className="text-xs text-muted-foreground">
                      {r.generation.generation} · {yearLabel(r.generation)}
                    </p>
                  </div>
                  <ChevronRight className="w-4 h-4 text-muted-foreground flex-shrink-0" />
                </button>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default CarSearch;