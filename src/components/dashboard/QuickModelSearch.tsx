import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Command, CommandEmpty, CommandGroup, CommandInput, CommandItem, CommandList } from '@/components/ui/command';
import { useCarGenerations } from '@/hooks/useDashboard';
import { formatMake } from '@/lib/format';
import BrandLogo from './BrandLogo';

interface Entry {
  make: string;
  model: string;
  generation: string;
  years: string;
}

const MAX_RESULTS = 8;

/**
 * One box instead of the make → model → generation picker the overview used to repeat from
 * the search page. Type "a3 8v" or "golf 7" and pick the line — the full picker with filters
 * still lives on the search page for anyone who wants to narrow the slice first.
 */
const QuickModelSearch = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { data: catalog } = useCarGenerations();
  const [query, setQuery] = useState('');
  const [focused, setFocused] = useState(false);

  const entries = useMemo((): Entry[] => {
    if (!catalog) return [];
    const list: Entry[] = [];
    Object.entries(catalog).forEach(([make, models]) =>
      Object.entries(models).forEach(([model, gens]) =>
        gens.forEach(g =>
          list.push({
            make,
            model,
            generation: g.generation,
            years: `${g.startYear}–${g.endYear ?? t('common.present')}`,
          }),
        ),
      ),
    );
    return list;
  }, [catalog, t]);

  // Every word typed has to appear somewhere in "make model generation years", in any order,
  // so "8v a3" and "a3 8v" find the same car. cmdk's own fuzzy match is too loose for 2k rows.
  const results = useMemo(() => {
    const words = query.toLowerCase().split(/\s+/).filter(Boolean);
    if (words.length === 0) return [];
    return entries
      .filter(e => {
        const haystack = `${e.make} ${e.model} ${e.generation} ${e.years}`.toLowerCase();
        return words.every(w => haystack.includes(w));
      })
      .slice(0, MAX_RESULTS);
  }, [entries, query]);

  const open = (e: Entry) =>
    navigate(`/analytics/${encodeURIComponent(e.make)}/${encodeURIComponent(e.model)}/${encodeURIComponent(e.generation)}`);

  return (
    <Command
      shouldFilter={false}
      className="relative card-glass overflow-visible border border-border/60 [&_[cmdk-input-wrapper]]:border-b-0"
      onKeyDown={e => {
        if (e.key === 'Escape') setQuery('');
      }}
    >
      <CommandInput
        value={query}
        onValueChange={setQuery}
        onFocus={() => setFocused(true)}
        onBlur={() => setFocused(false)}
        placeholder={t('carSearch.placeholder')}
        className="h-12 text-base"
        aria-label={t('carSearch.placeholder')}
      />
      {/* Floats over the page rather than pushing the stats down while you type. */}
      {focused && query.trim() && (
        <CommandList
          // Keep focus in the input while clicking a result, so the list isn't torn down mid-click.
          onMouseDown={e => e.preventDefault()}
          className="absolute left-0 right-0 top-full z-30 mt-1 max-h-80 rounded-lg border border-border bg-popover text-popover-foreground shadow-lg"
        >
          <CommandEmpty>{t('carSearch.noResults')}</CommandEmpty>
          <CommandGroup>
            {results.map(e => (
              <CommandItem
                key={`${e.make}|${e.model}|${e.generation}`}
                value={`${e.make}|${e.model}|${e.generation}`}
                onSelect={() => open(e)}
                className="group flex items-center gap-3 py-2.5"
              >
                <BrandLogo make={e.make} className="w-6 h-6" />
                <span className="font-medium">{formatMake(e.make)} {e.model}</span>
                <span className="px-2 py-0.5 rounded-md border border-current/30 text-xs opacity-80">{e.generation}</span>
                <span className="ml-auto text-xs opacity-70 tabular-nums">{e.years}</span>
              </CommandItem>
            ))}
          </CommandGroup>
        </CommandList>
      )}
    </Command>
  );
};

export default QuickModelSearch;
