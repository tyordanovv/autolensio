import type { SimpleIcon } from 'simple-icons';
import {
  siAcura, siAudi, siBentley, siBmw, siCadillac, siChevrolet,
  siChrysler, siCitroen, siDacia, siFiat, siFord, siHonda, siHyundai,
  siInfiniti, siJeep, siKia, siLada, siMaserati, siMazda, siMini,
  siMitsubishi, siNissan, siOpel, siPeugeot, siPolestar, siPorsche,
  siRenault, siRollsroyce, siSeat, siSkoda, siSubaru, siSuzuki, siTesla,
  siToyota, siVolkswagen, siVolvo,
} from 'simple-icons';

/** What BrandLogo actually needs to render a mark — simple-icons and our own custom marks both fit this. */
export interface BrandMark {
  title: string;
  hex: string;
  path: string;
  /** Native coordinate box for `path` — simple-icons is always 24x24, custom marks carry their own. */
  viewBox: string;
}

const SIMPLE_ICON_VIEWBOX = '0 0 24 24';

const fromSimpleIcon = (icon: SimpleIcon): BrandMark => ({
  title: icon.title,
  hex: icon.hex,
  path: icon.path,
  viewBox: SIMPLE_ICON_VIEWBOX,
});

// Only real, officially-provided brand marks from simple-icons — no
// generated placeholders. A make with no entry here (simple-icons doesn't
// carry it, e.g. Land Rover, or it's simply missing below) renders nothing
// rather than a fake logo.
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
  vw: siVolkswagen, // backend make slug for Volkswagen is 'vw', not 'volkswagen'
  volvo: siVolvo,
};

// simple-icons doesn't carry these — path data below is the official trademark
// artwork, sourced directly from each brand's Wikimedia Commons file page
// (not simple-icons, not a generated placeholder), each with its own native
// viewBox since neither is authored on simple-icons' 24x24 grid.
const CUSTOM_MARKS: Record<string, BrandMark> = {
  // https://commons.wikimedia.org/wiki/File:Mercedes-Benz_Star_(1969-1986,_2025-).svg
  mercedesbenz: {
    title: 'Mercedes-Benz',
    hex: '000000',
    viewBox: '0 0 1000 1000',
    path: 'M 732.04995,56.71176 C 891.25911,140.47867 1000,307.49219 1000,500 1000,692.5078 891.25911,860.04162 732.04995,943.28824 l 0,-57.23205 C 792.92404,849.6358 844.43288,798.64724 881.89386,738.29344 l -149.84391,-60.87409 0,-92.61186 164.41207,128.51197 C 930.80125,649.84391 950.05203,577.52341 950.05203,500 c 0,-163.37149 -87.40895,-306.97191 -218.00208,-386.05619 l 0,-57.23205 z M 500.52029,0 c 83.24662,0 161.81062,20.29136 231.52966,56.71176 l 0,57.23205 C 668.05411,75.44225 593.13215,52.54943 514.04787,49.94797 l 57.23205,409.4693 160.77003,125.39022 0,92.61186 -232.57024,-94.17273 -231.00937,94.69302 0,-92.09157 161.81062,-126.4308 56.71176,-409.4693 c -80.12487,2.60146 -154.52654,25.49428 -218.52238,63.99584 l 0,-57.23205 C 337.66909,20.29136 416.75338,0 500.52029,0 l 0,0 z m 231.52966,943.28824 c -69.71904,36.4204 -148.28304,57.23206 -231.52966,57.23206 -83.76691,0 -162.8512,-20.81166 -232.04995,-56.71177 l 0,-57.75234 c 67.63788,41.10302 147.24246,64.51613 232.04995,64.51613 84.2872,0 163.37149,-23.41311 231.52966,-64.51613 l 0,57.23205 z m -463.57961,0.52029 C 108.74089,860.04162 0,692.5078 0,500 0,307.49219 108.74089,140.47867 268.47034,56.71176 l 0,57.23205 C 137.35692,193.02809 49.947971,336.10822 49.947971,500 c 0,77.52341 19.771072,150.88449 54.110299,214.36004 l 164.41207,-128.51197 0,92.09157 -149.32362,61.39439 c 37.46098,59.8335 88.44953,110.30177 149.32362,146.72216 l 0,57.75234 z',
  },
  // https://commons.wikimedia.org/wiki/File:Lexus.svg — the source file is a single path
  // combining the oval "L" emblem (roughly x 0-150) with the "LEXUS" wordmark stretching out
  // to x 602. Cropping the viewBox to just the emblem's width avoids squashing the whole wide
  // lockup into a thin sliver inside a square chip; the wordmark simply falls outside the box.
  lexus: {
    title: 'Lexus',
    hex: '000000',
    viewBox: '0 0 160 131.70473',
    path: 'M 84.704167,22.970199 C 86.764955,23.027247 86.545978,24.475396 86.205112,24.974648 C 80.12338,34.435632 65.753144,51.09449 55.289759,69.37193 C 53.557436,72.333426 52.267318,74.512206 52.267318,77.762127 C 52.267318,82.168229 55.017987,87.377599 60.543774,89.613072 C 64.178853,91.069371 66.467121,91.114017 70.39027,91.170709 C 99.516608,92.071418 111.19322,91.28445 137.25637,90.40004 C 138.76157,90.395788 140.16117,89.381694 140.66432,88.769056 C 145.70326,83.51504 148.60806,74.070001 148.60806,65.736497 C 148.60806,47.175238 135.23987,30.45579 114.3861,22.414609 L 111.03909,26.706971 C 129.31653,34.261301 138.76157,49.349766 138.76157,65.509371 C 138.76157,69.144804 138.14468,72.666143 137.02889,76.02945 C 136.20153,78.374765 135.18318,79.721576 132.22133,79.766222 C 110.98204,80.220473 98.956766,80.55319 77.660782,79.993347 C 74.91401,79.936655 74.025703,78.934607 73.579246,76.759726 C 73.23838,75.469607 73.522554,74.398466 74.411215,72.779883 C 85.706215,52.77012 105.38326,29.899845 109.24582,24.475396 C 109.97999,23.473349 109.63523,21.452955 107.11558,20.783625 C 99.743734,18.604845 91.47153,17.720436 83.08523,17.720436 C 45.114444,17.874569 18.333067,39.231144 17.716531,65.736497 C 19.238027,97.552914 46.90346,113.98429 83.08523,113.98429 C 105.22523,113.98429 125.50676,106.15784 137.37401,93.747048 L 126.41137,94.189253 C 116.28885,103.19209 100.07255,108.0039 83.300309,108.0039 C 52.729719,108.0039 27.839051,92.801694 27.839051,65.509371 C 27.839051,42.034963 52.725467,22.913506 83.300309,22.913506 C 83.300309,22.913506 84.704167,22.970199 84.704167,22.970199 z M 335.84952,80.435552 L 356.52861,66.856537 L 325.22774,43.540159 L 325.22774,49.248427 L 278.92771,49.248427 C 272.88672,49.248427 267.91653,53.545041 267.01582,59.139568 L 320.69196,59.082876 L 320.69196,69.25819 L 279.65373,69.314883 C 273.17054,69.314883 267.85983,74.240434 267.57566,80.435552 L 335.84952,80.435552 z M 532.47471,49.077994 L 579.93943,49.077994 L 579.93943,39.073112 L 532.20719,39.073112 C 514.35565,39.073112 499.77034,52.713073 499.04006,69.818033 L 556.57841,69.757442 C 560.31483,69.757442 563.33337,72.220041 563.33337,75.185789 C 563.33337,78.204332 560.31093,80.610237 556.57841,80.610237 L 493.2301,80.605985 L 493.2301,39.073112 L 474.44136,39.073112 L 474.44136,80.334214 L 436.7101,80.334214 C 431.17191,79.433505 429.43569,75.412915 429.43569,67.58256 L 429.43959,39.073112 L 399.14077,39.073112 L 371.90125,56.733663 L 348.19936,39.073112 L 275.29263,39.073112 C 259.13302,39.073112 245.66314,50.193781 242.69739,65.006222 L 257.34365,65.006222 C 251.81786,68.755041 247.5659,74.070001 245.21668,80.338466 L 198.85995,80.334214 C 193.39511,79.433505 191.60184,75.412915 191.60184,67.58256 L 191.60574,39.073112 L 172.8698,39.073112 L 172.8698,65.679805 C 172.08283,83.299962 181.64125,89.613072 192.54684,90.615119 L 338.19448,90.610867 L 365.03255,73.278781 L 388.46231,90.842245 L 417.13014,90.842245 L 380.63231,63.391537 L 410.64695,43.937718 L 410.70365,65.679805 C 409.93298,83.299962 420.43286,89.613072 431.34235,90.615119 L 567.64203,90.610867 C 577.03427,90.610867 584.64565,83.742166 584.64565,75.185789 C 584.64565,66.681852 577.03038,59.813151 567.64203,59.813151 L 520.56707,59.813151 C 521.00927,53.82886 526.16195,49.077994 532.47471,49.077994 L 532.47471,49.077994 z',
  },
};

const normalize = (make: string) => make.toLowerCase().replace(/[^a-z0-9]/g, '');

export const getBrandIcon = (make: string): BrandMark | null => {
  const slug = normalize(make);
  const custom = CUSTOM_MARKS[slug];
  if (custom) return custom;
  const icon = ICONS_BY_SLUG[slug];
  return icon ? fromSimpleIcon(icon) : null;
};
