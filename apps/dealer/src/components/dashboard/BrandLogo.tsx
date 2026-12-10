import { getBrandIcon } from '@/lib/carBrandIcons';
import { formatMake } from '@/lib/format';
import { cn } from '@/lib/utils';

interface BrandLogoProps {
  make: string;
  /** Sizing/spacing for the chip wrapper, e.g. "w-8 h-8". */
  className?: string;
}

// Real brand mark from simple-icons, in the brand's own color, on a fixed
// white chip — several official marks are pure black (Jeep, Mini, Peugeot,
// Polestar…) and would vanish directly on this app's dark theme otherwise.
// Makes with no icon in our mapping (Alfa Romeo, Dongfeng…) get a lettered chip of the
// same size, so a list doesn't alternate between rows with a logo and rows without one.
const BrandLogo = ({ make, className }: BrandLogoProps) => {
  const icon = getBrandIcon(make);

  if (!icon) {
    const initials = formatMake(make)
      .split(/[\s-]+/)
      .filter(Boolean)
      .slice(0, 2)
      .map(word => word[0])
      .join('')
      .toUpperCase();
    return (
      <span
        aria-hidden
        className={cn(
          'inline-flex items-center justify-center shrink-0 rounded-md bg-muted text-muted-foreground text-[10px] font-semibold',
          className,
        )}
      >
        {initials}
      </span>
    );
  }

  return (
    <span className={cn('inline-flex items-center justify-center shrink-0 rounded-md bg-white p-1', className)}>
      <svg role="img" aria-label={icon.title} viewBox={icon.viewBox} fill={`#${icon.hex}`} className="w-full h-full">
        <path d={icon.path} />
      </svg>
    </span>
  );
};

export default BrandLogo;
