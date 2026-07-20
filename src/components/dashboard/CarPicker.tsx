import { useState, useMemo } from 'react';
import { Check, ChevronsUpDown, Car, Loader2 } from 'lucide-react';
import { cn } from '@/lib/utils';
import { Button } from '@/components/ui/button';
import { Command, CommandEmpty, CommandGroup, CommandInput, CommandItem, CommandList } from '@/components/ui/command';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { useCarGenerations } from '@/hooks/useDashboard';
import { CarGenerationDto } from '@/types/dashboard';
import { CarDetailFilters } from '@/services/dashboardApi';
import CarFilterFields from '@/components/dashboard/CarFilterFields';
import { useTranslation } from 'react-i18next';

const cap = (s: string) => s.charAt(0).toUpperCase() + s.slice(1);

interface CarPickerProps {
  onSelect: (make: string, model: string, generation: string, filters?: CarDetailFilters) => void;
  defaultMake?: string;
  defaultModel?: string;
  defaultGeneration?: string;
  /** When true, expose the optional PS/year/km/fuel/gearbox/drive filters below the selects. */
  showFilters?: boolean;
}

const CarPicker = ({ onSelect, defaultMake = '', defaultModel = '', defaultGeneration = '', showFilters = false }: CarPickerProps) => {
  const { t } = useTranslation();
  const { data: generations, isLoading } = useCarGenerations();

  const [make, setMake] = useState(defaultMake);
  const [model, setModel] = useState(defaultModel);
  const [generation, setGeneration] = useState(defaultGeneration);
  const [filters, setFilters] = useState<CarDetailFilters>({});
  const [makeOpen, setMakeOpen] = useState(false);
  const [modelOpen, setModelOpen] = useState(false);

  const makes = useMemo(() => {
    if (!generations) return [];
    return Object.keys(generations).sort((a, b) => a.localeCompare(b, undefined, { sensitivity: 'base' }));
  }, [generations]);

  const models = useMemo(() => {
    if (!generations || !make) return [];
    return Object.keys(generations[make] ?? {}).sort((a, b) => a.localeCompare(b, undefined, { sensitivity: 'base' }));
  }, [generations, make]);

  const generationOptions = useMemo((): CarGenerationDto[] => {
    if (!generations || !make || !model) return [];
    return generations[make]?.[model] ?? [];
  }, [generations, make, model]);

  const handleMakeSelect = (value: string) => {
    setMake(value);
    setModel('');
    setGeneration('');
    setMakeOpen(false);
  };

  const handleModelSelect = (value: string) => {
    setModel(value);
    setGeneration('');
    setModelOpen(false);
  };

  const yearLabel = (gen: CarGenerationDto) =>
    `${gen.startYear}–${gen.endYear ?? t('common.present')}`;

  const submitButton = (
    <Button
      onClick={() => onSelect(make, model, generation, showFilters ? filters : undefined)}
      disabled={!make || !model || !generation}
      // Only the filters variant is the Analytics page's picker — the plain
      // Dashboard picker shares this same button but isn't the search tour's target.
      data-tour={showFilters ? 'search-cta' : undefined}
      className="h-10 px-6 w-full sm:w-auto shrink-0"
    >
      <Car className="mr-2 h-4 w-4" />
      {t('carPicker.viewAnalytics')}
    </Button>
  );

  return (
    <div className="flex flex-col gap-4">
    <div className="flex flex-col sm:flex-row gap-3 items-end">
      {/* Make */}
      <div className="flex flex-col gap-1.5 w-full sm:flex-1">
        <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">
          {t('soldPerformance.make')}
        </label>
        <Popover open={makeOpen} onOpenChange={setMakeOpen}>
          <PopoverTrigger asChild>
            <Button
              variant="outline"
              role="combobox"
              aria-expanded={makeOpen}
              disabled={isLoading}
              className="w-full justify-between h-10 bg-background/50 border-border/60 hover:bg-accent/10 font-normal"
            >
              {isLoading ? (
                <span className="flex items-center gap-2 text-muted-foreground">
                  <Loader2 className="h-4 w-4 animate-spin" />
                </span>
              ) : make ? (
                <span>{cap(make)}</span>
              ) : (
                <span className="text-muted-foreground">{t('carPicker.makePlaceholder')}</span>
              )}
              <ChevronsUpDown className="ml-2 h-4 w-4 shrink-0 opacity-50" />
            </Button>
          </PopoverTrigger>
          <PopoverContent className="w-[--radix-popover-trigger-width] p-0" align="start">
            <Command>
              <CommandInput placeholder={t('carPicker.makeSearch')} />
              <CommandList>
                <CommandEmpty>{t('carPicker.noResults')}</CommandEmpty>
                <CommandGroup>
                  {makes.map(m => (
                    <CommandItem key={m} value={m} onSelect={handleMakeSelect}>
                      <Check className={cn('mr-2 h-4 w-4', make === m ? 'opacity-100' : 'opacity-0')} />
                      {cap(m)}
                    </CommandItem>
                  ))}
                </CommandGroup>
              </CommandList>
            </Command>
          </PopoverContent>
        </Popover>
      </div>

      {/* Model */}
      <div className="flex flex-col gap-1.5 w-full sm:flex-1">
        <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">
          {t('soldPerformance.model')}
        </label>
        <Popover open={modelOpen} onOpenChange={setModelOpen}>
          <PopoverTrigger asChild>
            <Button
              variant="outline"
              role="combobox"
              aria-expanded={modelOpen}
              disabled={!make}
              className="w-full justify-between h-10 bg-background/50 border-border/60 hover:bg-accent/10 font-normal"
            >
              {model ? (
                <span>{cap(model)}</span>
              ) : (
                <span className="text-muted-foreground">{t('carPicker.modelPlaceholder')}</span>
              )}
              <ChevronsUpDown className="ml-2 h-4 w-4 shrink-0 opacity-50" />
            </Button>
          </PopoverTrigger>
          <PopoverContent className="w-[--radix-popover-trigger-width] p-0" align="start">
            <Command>
              <CommandInput placeholder={t('carPicker.modelSearch')} />
              <CommandList>
                <CommandEmpty>{t('carPicker.noResults')}</CommandEmpty>
                <CommandGroup>
                  {models.map(m => (
                    <CommandItem key={m} value={m} onSelect={handleModelSelect}>
                      <Check className={cn('mr-2 h-4 w-4', model === m ? 'opacity-100' : 'opacity-0')} />
                      {cap(m)}
                    </CommandItem>
                  ))}
                </CommandGroup>
              </CommandList>
            </Command>
          </PopoverContent>
        </Popover>
      </div>

      {/* Generation */}
      <div className="flex flex-col gap-1.5 w-full sm:flex-1">
        <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">
          {t('soldPerformance.generation')}
        </label>
        <Select value={generation} onValueChange={setGeneration} disabled={!model}>
          <SelectTrigger className="h-10 bg-background/50 border-border/60 focus:border-primary">
            <SelectValue placeholder={t('carPicker.generationPlaceholder')} />
          </SelectTrigger>
          <SelectContent>
            {generationOptions.map(g => (
              <SelectItem key={g.generation} value={g.generation}>
                {g.generation} · {yearLabel(g)}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      {/* Submit — inline with the selects when the filter grid is hidden */}
      {!showFilters && submitButton}
    </div>

      {showFilters && (
        <CarFilterFields filters={filters} onChange={patch => setFilters(f => ({ ...f, ...patch }))} />
      )}
      {showFilters && <div className="flex justify-end">{submitButton}</div>}
    </div>
  );
};

export default CarPicker;
