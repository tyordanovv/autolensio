import type { SimpleIcon } from 'simple-icons';
import {
  siAcura, siAudi, siBentley, siBmw, siCadillac, siChevrolet,
  siChrysler, siCitroen, siDacia, siFiat, siFord, siHonda, siHyundai,
  siInfiniti, siJeep, siKia, siLada, siMaserati, siMazda, siMini,
  siMitsubishi, siNissan, siOpel, siPeugeot, siPolestar, siPorsche,
  siRenault, siRollsroyce, siSeat, siSkoda, siSubaru, siSuzuki, siTesla,
  siToyota, siVolkswagen, siVolvo,
} from 'simple-icons';

// Only real, officially-provided brand marks from simple-icons — no
// generated placeholders. A make with no entry here (either simple-icons
// doesn't carry it, e.g. Mercedes-Benz/Land Rover/Lexus, or it's simply
// missing below) renders nothing rather than a fake logo.
const ICONS_BY_SLUG: Record<string, SimpleIcon> = {
  acura: siAcura,
  audi: siAudi,
  bentley: siBentley,
  bmw: siBmw,
  cadillac: siCadillac,
  chevrolet: siChevrolet,
  chrysler: siChrysler,
  citroen: siCitroen,
  dacia: siDacia,
  fiat: siFiat,
  ford: siFord,
  honda: siHonda,
  hyundai: siHyundai,
  infiniti: siInfiniti,
  jeep: siJeep,
  kia: siKia,
  lada: siLada,
  maserati: siMaserati,
  mazda: siMazda,
  mini: siMini,
  mitsubishi: siMitsubishi,
  nissan: siNissan,
  opel: siOpel,
  peugeot: siPeugeot,
  polestar: siPolestar,
  porsche: siPorsche,
  renault: siRenault,
  rollsroyce: siRollsroyce,
  seat: siSeat,
  skoda: siSkoda,
  subaru: siSubaru,
  suzuki: siSuzuki,
  tesla: siTesla,
  toyota: siToyota,
  volkswagen: siVolkswagen,
  volvo: siVolvo,
};

const normalize = (make: string) => make.toLowerCase().replace(/[^a-z0-9]/g, '');

export const getBrandIcon = (make: string): SimpleIcon | null =>
  ICONS_BY_SLUG[normalize(make)] ?? null;
