import { getBrandIcon } from '@/lib/carBrandIcons';
import { cn } from '@/lib/utils';

interface BrandLogoProps {
  make: string;
  /** Sizing/spacing for the chip wrapper, e.g. "w-8 h-8". */
  className?: string;
}

// Real brand mark from simple-icons, in the brand's own color, on a fixed
// white chip — several official marks are pure black (Jeep, Mini, Peugeot,
// Polestar…) and would vanish directly on this app's dark theme otherwise.
// Renders nothing (not a placeholder) when the make has no icon in our mapping.
const BrandLogo = ({ make, className }: BrandLogoProps) => {
  const icon = getBrandIcon(make);
  if (!icon) return null;

  return (
    <span className={cn('inline-flex items-center justify-center shrink-0 rounded-md bg-white p-1', className)}>
      <svg role="img" aria-label={icon.title} viewBox={icon.viewBox} fill={`#${icon.hex}`} className="w-full h-full">
        <path d={icon.path} />
      </svg>
    </span>
  );
};

export default BrandLogo;
