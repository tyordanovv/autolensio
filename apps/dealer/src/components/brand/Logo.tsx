import { cn } from '@/lib/utils';

const RING = 'M8 32a22 22 0 1 1 44 0a22 22 0 1 1-44 0ZM17 32a13 13 0 1 0 26 0a13 13 0 1 0-26 0Z';

/**
 * The Autolensio mark: a lowercase "a" drawn as a lens ring, a stem and an iris.
 *
 * Plain, the ring and stem take the current text colour and the iris the theme's primary, so it
 * follows light and dark on its own. With `tile` it becomes the app icon: white on a brand-blue
 * rounded square, for places where the mark stands alone (auth pages, favicons).
 *
 * Decorative by default; pass `title` where nothing next to it names the product.
 */
export const LogoMark = ({
  tile = false,
  title,
  className,
  irisClassName = 'fill-primary',
}: {
  tile?: boolean;
  title?: string;
  className?: string;
  /** The iris colour; on the ink sidebar it is the band's lighter signal blue. */
  irisClassName?: string;
}) => (
  <svg
    viewBox="0 0 64 64"
    className={className}
    focusable="false"
    {...(title ? { role: 'img', 'aria-label': title } : { 'aria-hidden': true })}
  >
    {tile && <rect width="64" height="64" rx="14" fill="#0C56E9" />}
    <g transform={tile ? 'translate(10 10) scale(0.6875)' : undefined}>
      <path fill={tile ? '#FFFFFF' : 'currentColor'} d={RING} />
      <rect fill={tile ? '#FFFFFF' : 'currentColor'} x="47" y="10" width="9" height="44" rx="2" />
      <circle className={tile ? undefined : irisClassName} fill={tile ? '#FFFFFF' : undefined} cx="30" cy="32" r="5.5" />
    </g>
  </svg>
);

/** The wordmark: always lowercase, set in Manrope ExtraBold (loaded as a ten-letter subset in index.html). */
export const Wordmark = ({ className }: { className?: string }) => (
  <span
    className={cn('font-extrabold leading-none tracking-[-0.03em]', className)}
    style={{ fontFamily: 'Manrope, var(--font-sans)' }}
  >
    autolensio
  </span>
);
