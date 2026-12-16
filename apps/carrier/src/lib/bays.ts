export interface BayLayout {
  /** Bays on the top deck, then on the bottom deck. */
  top: number;
  bottom: number;
  /** Bays per deck the drawing makes room for (the bottom deck's count). */
  perDeck: number;
}

/** Half the bays on each deck; an odd one goes to the lower deck, as on real transporters. */
export function bayLayout(capacity: number): BayLayout {
  const total = Math.max(1, Math.round(capacity));
  const top = Math.floor(total / 2);
  const bottom = total - top;
  return { top, bottom, perDeck: Math.max(top, bottom) };
}
