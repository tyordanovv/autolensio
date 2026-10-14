import { useState, useMemo } from 'react';
import { Car } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useCarGenerations } from '@/hooks/useDashboard';
import { CarGenerationDto } from '@/types/dashboard';
import { CarDetailFilters } from '@/services/dashboardApi';
import CarFilterFields from '@/components/dashboard/CarFilterFields';
import SearchableSelect from '@/components/dashboard/SearchableSelect';
import { formatMake } from '@/lib/format';
import { useTranslation } from 'react-i18next';

interface CarPickerProps {
  onSelect: (make: string, model: string, generation: string, filters?: CarDetailFilters) => void;
  defaultMake?: string;
  defaultModel?: string;
  defaultGeneration?: string;
  /** When true, expose the optional PS/year/km/fuel/gearbox/drive filters below the selects. */
  showFilters?: boolean;
}

const byName = (a: string, b: string) => a.localeCompare(b, undefined, { sensitivity: 'base' });

const CarPicker = ({ onSelect, defaultMake = '', defaultModel = '', defaultGeneration = '', showFilters = false }: CarPickerProps) => {
  const { t } = useTranslation();
  const { data: generations, isLoading } = useCarGenerations();

  const [make, setMake] = useState(defaultMake);
  const [model, setModel] = useState(defaultModel);
  const [generation, setGeneration] = useState(defaultGeneration);
  const [filters, setFilters] = useState<CarDetailFilters>({});

  const makes = useMemo(() => Object.keys(generations ?? {}).sort(byName), [generations]);

  const models = useMemo(
    () => (make ? Object.keys(generations?.[make] ?? {}).sort(byName) : []),
    [generations, make],
  );

  const generationOptions = useMemo(
    (): CarGenerationDto[] => (make && model ? generations?.[make]?.[model] ?? [] : []),
    [generations, make, model],
  );

  const selectedGeneration = generationOptions.find(g => g.generation === generation) ?? null;

  const handleMakeSelect = (value: string) => {
    setMake(value);
    setModel('');
    setGeneration('');
  };

  // A model with a single generation has nothing to choose — pick it, rather than leave the
  // button disabled waiting on a step that has only one answer.
  const handleModelSelect = (value: string) => {
    setModel(value);
    const gens = generations?.[make]?.[value] ?? [];
    setGeneration(gens.length === 1 ? gens[0].generation : '');
  };

  const yearLabel = (gen: CarGenerationDto) =>
    `${gen.startYear}–${gen.endYear ?? t('common.present')}`;

  const ready = !!make && !!model && !!generation;

  const submitButton = (
    <Button
      onClick={() => onSelect(make, model, generation, showFilters ? filters : undefined)}
      disabled={!ready}
      // Only the filters variant is the Analytics page's picker — the plain
      // Dashboard picker shares this same button but isn't the search tour's target.
      data-tour={showFilters ? 'search-cta' : undefined}
      className="h-10 px-6 w-full sm:w-auto shrink-0"
    >
      <Car className="mr-2 h-4 w-4" />
      {t('carPicker.viewAnalytics')}
    </Button>
  );

  // The button used to sit disabled with no word on why. Say what is still missing.
  const missingHint = !ready && (
    <p className="text-xs text-muted-foreground sm:mr-auto">{t('carPicker.selectAllHint')}</p>
  );

  const label = (text: string) => (
    <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{text}</label>
  );

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-col sm:flex-row gap-3 items-end">
        <div className="flex flex-col gap-1.5 w-full sm:flex-1">
          {label(t('soldPerformance.make'))}
          <SearchableSelect
            value={make}
            onChange={handleMakeSelect}
            options={makes.map(m => ({ value: m, label: formatMake(m) }))}
            placeholder={t('carPicker.makePlaceholder')}
            searchPlaceholder={t('carPicker.makeSearch')}
            emptyText={t('carPicker.noResults')}
            loading={isLoading}
          />
        </div>

        <div className="flex flex-col gap-1.5 w-full sm:flex-1">
          {label(t('soldPerformance.model'))}
          <SearchableSelect
            value={model}
            onChange={handleModelSelect}
            options={models.map(m => ({ value: m, label: m }))}
            placeholder={make ? t('carPicker.modelPlaceholder') : t('carPicker.selectMakeFirst')}
            searchPlaceholder={t('carPicker.modelSearch')}
            emptyText={t('carPicker.noResults')}
            disabled={!make}
          />
        </div>

        <div className="flex flex-col gap-1.5 w-full sm:flex-1">
          {label(t('soldPerformance.generation'))}
          <SearchableSelect
            value={generation}
            onChange={setGeneration}
            options={generationOptions.map(g => ({
              value: g.generation,
              label: `${g.generation} · ${yearLabel(g)}`,
            }))}
            placeholder={model ? t('carPicker.generationPlaceholder') : t('carPicker.selectModelFirst')}
            searchPlaceholder={t('carPicker.generationSearch')}
            emptyText={t('carPicker.noResults')}
            disabled={!model}
          />
        </div>

        {/* Submit — inline with the selects when the filter grid is hidden */}
        {!showFilters && submitButton}
      </div>

      {showFilters && (
        <CarFilterFields
          filters={filters}
          onChange={patch => setFilters(f => ({ ...f, ...patch }))}
          yearRange={selectedGeneration ? [selectedGeneration.startYear, selectedGeneration.endYear] : undefined}
        />
      )}
      {showFilters ? (
        <div className="flex flex-col-reverse sm:flex-row sm:items-center sm:justify-end gap-2">
          {missingHint}
          {submitButton}
        </div>
      ) : (
        missingHint
      )}
    </div>
  );
};

export default CarPicker;
