/*
 * The map behind Заявки: the same dotted Europe and the same projection as the carrier demo
 * (voz-demo.autolensio.com), so cities land where the demo drew them. A Lambert conformal conic
 * (standard parallels 39° and 51°, central meridian 16°) scaled into a 600 × 424 box: Lisbon to the
 * Black Sea, Scotland to Sicily. Cities come from a small gazetteer below, matched on Bulgarian,
 * English and local spellings; a city it does not know sits at its country's centre, nudged by
 * its name so two unknown cities in one country don't cover each other.
 */

export const MAP_W = 600;
export const MAP_H = 424;

const RAD = Math.PI / 180;
const N = 0.70841;
const F = 1.85342;
const LON0 = 16;
const SCALE = 1247.5;
const X0 = 304.166;
const Y0 = -991.273;

export interface Point {
  x: number;
  y: number;
}

/** Latitude and longitude in degrees to map units; may fall outside the box (see clampToMap). */
export function project(lat: number, lon: number): Point {
  const rho = F / Math.pow(Math.tan(Math.PI / 4 + (lat * RAD) / 2), N);
  const theta = N * (lon - LON0) * RAD;
  return { x: SCALE * rho * Math.sin(theta) + X0, y: SCALE * rho * Math.cos(theta) + Y0 };
}

const EDGE = 8;
export const clampToMap = (p: Point): Point => ({
  x: Math.min(MAP_W - EDGE, Math.max(EDGE, p.x)),
  y: Math.min(MAP_H - EDGE, Math.max(EDGE, p.y)),
});

/*
 * Land, as rows of a hex grid: 61 rows 6.93 units apart, 75 columns 8 apart, odd rows shifted by
 * half a column. Anything but "." is land ("*" is where the demo lit the Balkans; here every dot
 * is plain and the carrier's own routes light up instead). Taken from the carrier demo.
 */
const LAND = [
  "####....###...............###...####..........###############..............",
  "###....###...............###..##.##..........################..............",
  "##.....#####...............###.#.##...........################.............",
  "##.....#####..............#.#..................###############.............",
  "##.....#####...............#..##.................##############............",
  "#...#######...............##.....#.....###......################...........",
  "#....#######...............###..##....###########################..........",
  "....########...........#.######################################............",
  "...###########.......##.########################################...........",
  "....##########.....############################################..###.......",
  ".....#########.....##################################################......",
  "...##########.....##################################################.......",
  "...#########......#####################################################....",
  ".###..#######.....#####################################################..#.",
  "..............#############################################################",
  ".............#############################################################.",
  ".............##############################################################",
  "......#....###############################################################.",
  ".......##.#################################################################",
  ".###..####################################################################.",
  ".##########################################################################",
  ".#########################################################################.",
  "...########################################################################",
  "....######################################################################.",
  ".....######################################################################",
  "....######################################################################.",
  ".....####################################################################..",
  "......###########################################################.#######..",
  "......###########################################################..##......",
  ".....############################################################..........",
  "......##########################################################...........",
  ".....#################################*########################............",
  ".....################################****###***#################...........",
  "....############################.###***********################............",
  ".....##########################..***************###############............",
  "....###########################..***************##############.............",
  "###############################.....***************########*###............",
  "#######################..#####......***************######*****.............",
  "##############.######......#####....***************#**********.............",
  "############.....##.......######.....************************..............",
  "############...............######.......****#*****************...........##",
  "############............#..######.......***###*#************...........###.",
  "############............#...######........*######*************........#####",
  "###########............##...######.........#######*********###.......#####.",
  "#########..............##.....#####.........########******#####......######",
  "#######................#......########.......#######**#***################.",
  "######.........................#######.......################....##########",
  "####...................#.........######......##########...##....##########.",
  "####..................###.........#######....#########.....################",
  "###......##...........###..........#######...######.##.....###############.",
  "####......#...........###...........####..#..#######.....#.################",
  "####..................##.............##...#...######........##############.",
  "###...................###.............##.......######......#.##############",
  "##...................##...............##.......#####...#....##############.",
  "......................................##........#####.#....################",
  ".....................................##.........######.......#############.",
  "......................................#........#..##.##......##############",
  "..............................######.#...........####..#.#....############.",
  "...............................#####..............####........########...##",
  "...###########..#.#...###.......####..............###...#....#....###......",
  "###########################.......###...............#...#.......#..........",
];

export const LAND_ROWS = LAND;
const ROW_STEP = 6.93;

/** Every land dot, in map units. */
export const LAND_DOTS: readonly Point[] = LAND.flatMap((row, r) =>
  [...row].flatMap((cell, c) => (cell !== "." ? [{ x: 4 + c * 8 + (r % 2 ? 4 : 0), y: 4 + r * ROW_STEP }] : [])),
);

interface Place {
  cc: string;
  lat: number;
  lon: number;
  names: string[];
}

/** The pickup and delivery cities these trips actually run through, most of them in three spellings. */
const PLACES: Place[] = [
  // Bulgaria
  { cc: "BG", lat: 42.6977, lon: 23.3219, names: ["София", "Sofia"] },
  { cc: "BG", lat: 42.1354, lon: 24.7453, names: ["Пловдив", "Plovdiv"] },
  { cc: "BG", lat: 43.2141, lon: 27.9147, names: ["Варна", "Varna"] },
  { cc: "BG", lat: 42.5048, lon: 27.4626, names: ["Бургас", "Burgas"] },
  { cc: "BG", lat: 43.8356, lon: 25.9657, names: ["Русе", "Ruse", "Rousse"] },
  { cc: "BG", lat: 42.4258, lon: 25.6345, names: ["Стара Загора", "Stara Zagora"] },
  { cc: "BG", lat: 43.417, lon: 24.6067, names: ["Плевен", "Pleven"] },
  { cc: "BG", lat: 43.0757, lon: 25.6172, names: ["Велико Търново", "Veliko Tarnovo", "Veliko Turnovo"] },
  { cc: "BG", lat: 42.0209, lon: 23.0943, names: ["Благоевград", "Blagoevgrad"] },
  { cc: "BG", lat: 43.2706, lon: 26.9229, names: ["Шумен", "Shumen"] },
  { cc: "BG", lat: 43.5726, lon: 27.8273, names: ["Добрич", "Dobrich"] },
  { cc: "BG", lat: 42.6817, lon: 26.3229, names: ["Сливен", "Sliven"] },
  { cc: "BG", lat: 42.6052, lon: 23.0378, names: ["Перник", "Pernik"] },
  { cc: "BG", lat: 41.9344, lon: 25.5554, names: ["Хасково", "Haskovo"] },
  { cc: "BG", lat: 42.4842, lon: 26.5035, names: ["Ямбол", "Yambol"] },
  { cc: "BG", lat: 42.1928, lon: 24.3336, names: ["Пазарджик", "Pazardzhik"] },
  { cc: "BG", lat: 43.2102, lon: 23.5529, names: ["Враца", "Vratsa"] },
  { cc: "BG", lat: 42.8742, lon: 25.3187, names: ["Габрово", "Gabrovo"] },
  { cc: "BG", lat: 43.9962, lon: 22.8679, names: ["Видин", "Vidin"] },
  { cc: "BG", lat: 43.4085, lon: 23.2257, names: ["Монтана", "Montana"] },
  { cc: "BG", lat: 41.6338, lon: 25.3777, names: ["Кърджали", "Kardzhali"] },
  { cc: "BG", lat: 42.2839, lon: 22.6911, names: ["Кюстендил", "Kyustendil"] },
  { cc: "BG", lat: 43.2512, lon: 26.5722, names: ["Търговище", "Targovishte"] },
  { cc: "BG", lat: 43.137, lon: 24.7142, names: ["Ловеч", "Lovech"] },
  { cc: "BG", lat: 44.1171, lon: 27.2606, names: ["Силистра", "Silistra"] },
  { cc: "BG", lat: 43.5333, lon: 26.5167, names: ["Разград", "Razgrad"] },
  { cc: "BG", lat: 41.5774, lon: 24.7011, names: ["Смолян", "Smolyan"] },
  { cc: "BG", lat: 41.3954, lon: 23.2068, names: ["Петрич", "Petrich"] },
  { cc: "BG", lat: 41.5667, lon: 23.2833, names: ["Сандански", "Sandanski"] },
  { cc: "BG", lat: 42.0167, lon: 24.8667, names: ["Асеновград", "Asenovgrad"] },
  { cc: "BG", lat: 42.6194, lon: 25.393, names: ["Казанлък", "Kazanlak"] },
  { cc: "BG", lat: 42.2667, lon: 23.1167, names: ["Дупница", "Dupnitsa"] },
  { cc: "BG", lat: 43.1283, lon: 25.7006, names: ["Горна Оряховица", "Gorna Oryahovitsa"] },
  { cc: "BG", lat: 43.6167, lon: 25.35, names: ["Свищов", "Svishtov"] },
  // Germany
  { cc: "DE", lat: 48.1351, lon: 11.582, names: ["Мюнхен", "Munich", "München"] },
  { cc: "DE", lat: 52.52, lon: 13.405, names: ["Берлин", "Berlin"] },
  { cc: "DE", lat: 53.5511, lon: 9.9937, names: ["Хамбург", "Hamburg"] },
  { cc: "DE", lat: 50.1109, lon: 8.6821, names: ["Франкфурт", "Frankfurt", "Frankfurt am Main"] },
  { cc: "DE", lat: 48.7758, lon: 9.1829, names: ["Щутгарт", "Stuttgart"] },
  { cc: "DE", lat: 50.9375, lon: 6.9603, names: ["Кьолн", "Cologne", "Köln"] },
  { cc: "DE", lat: 51.2277, lon: 6.7735, names: ["Дюселдорф", "Düsseldorf"] },
  { cc: "DE", lat: 49.4521, lon: 11.0767, names: ["Нюрнберг", "Nuremberg", "Nürnberg"] },
  { cc: "DE", lat: 51.3397, lon: 12.3731, names: ["Лайпциг", "Leipzig"] },
  { cc: "DE", lat: 51.0504, lon: 13.7373, names: ["Дрезден", "Dresden"] },
  { cc: "DE", lat: 52.3759, lon: 9.732, names: ["Хановер", "Hanover", "Hannover"] },
  { cc: "DE", lat: 53.0793, lon: 8.8017, names: ["Бремен", "Bremen"] },
  { cc: "DE", lat: 53.5396, lon: 8.5809, names: ["Бремерхафен", "Bremerhaven"] },
  { cc: "DE", lat: 51.5136, lon: 7.4653, names: ["Дортмунд", "Dortmund"] },
  { cc: "DE", lat: 51.4556, lon: 7.0116, names: ["Есен", "Essen"] },
  { cc: "DE", lat: 51.4344, lon: 6.7623, names: ["Дуисбург", "Duisburg"] },
  { cc: "DE", lat: 51.4818, lon: 7.2162, names: ["Бохум", "Bochum"] },
  { cc: "DE", lat: 48.3705, lon: 10.8978, names: ["Аугсбург", "Augsburg"] },
  { cc: "DE", lat: 49.0134, lon: 12.1016, names: ["Регенсбург", "Regensburg"] },
  { cc: "DE", lat: 48.7665, lon: 11.4258, names: ["Инголщат", "Ingolstadt"] },
  { cc: "DE", lat: 49.4875, lon: 8.466, names: ["Манхайм", "Mannheim"] },
  { cc: "DE", lat: 49.0069, lon: 8.4037, names: ["Карлсруе", "Karlsruhe"] },
  { cc: "DE", lat: 47.999, lon: 7.8421, names: ["Фрайбург", "Freiburg"] },
  { cc: "DE", lat: 50.7374, lon: 7.0982, names: ["Бон", "Bonn"] },
  { cc: "DE", lat: 49.7913, lon: 9.9534, names: ["Вюрцбург", "Würzburg"] },
  { cc: "DE", lat: 48.5665, lon: 13.4312, names: ["Пасау", "Passau"] },
  { cc: "DE", lat: 47.8571, lon: 12.1181, names: ["Розенхайм", "Rosenheim"] },
  { cc: "DE", lat: 48.4011, lon: 9.9876, names: ["Улм", "Ulm"] },
  { cc: "DE", lat: 49.2402, lon: 6.9969, names: ["Саарбрюкен", "Saarbrücken"] },
  { cc: "DE", lat: 52.4227, lon: 10.7865, names: ["Волфсбург", "Wolfsburg"] },
  { cc: "DE", lat: 52.0302, lon: 8.5325, names: ["Билефелд", "Bielefeld"] },
  { cc: "DE", lat: 51.9607, lon: 7.6261, names: ["Мюнстер", "Münster"] },
  { cc: "DE", lat: 50.7753, lon: 6.0839, names: ["Аахен", "Aachen"] },
  { cc: "DE", lat: 49.1427, lon: 9.2109, names: ["Хайлброн", "Heilbronn"] },
  { cc: "DE", lat: 52.2689, lon: 10.5268, names: ["Брауншвайг", "Braunschweig", "Brunswick"] },
  { cc: "DE", lat: 50.9848, lon: 11.0299, names: ["Ерфурт", "Erfurt"] },
  { cc: "DE", lat: 54.3233, lon: 10.1228, names: ["Кил", "Kiel"] },
  // Austria
  { cc: "AT", lat: 48.2082, lon: 16.3738, names: ["Виена", "Vienna", "Wien"] },
  { cc: "AT", lat: 47.0707, lon: 15.4395, names: ["Грац", "Graz"] },
  { cc: "AT", lat: 48.3069, lon: 14.2858, names: ["Линц", "Linz"] },
  { cc: "AT", lat: 47.8095, lon: 13.055, names: ["Залцбург", "Salzburg"] },
  { cc: "AT", lat: 47.2692, lon: 11.4041, names: ["Инсбрук", "Innsbruck"] },
  { cc: "AT", lat: 46.6247, lon: 14.3053, names: ["Клагенфурт", "Klagenfurt"] },
  { cc: "AT", lat: 46.6111, lon: 13.8558, names: ["Вилах", "Villach"] },
  { cc: "AT", lat: 48.1575, lon: 14.0289, names: ["Велс", "Wels"] },
  { cc: "AT", lat: 48.2047, lon: 15.6256, names: ["Санкт Пьолтен", "St. Pölten", "Sankt Pölten"] },
  // Italy
  { cc: "IT", lat: 45.4642, lon: 9.19, names: ["Милано", "Milan", "Milano"] },
  { cc: "IT", lat: 45.0703, lon: 7.6869, names: ["Торино", "Turin", "Torino"] },
  { cc: "IT", lat: 45.4384, lon: 10.9916, names: ["Верона", "Verona"] },
  { cc: "IT", lat: 44.4949, lon: 11.3426, names: ["Болоня", "Bologna"] },
  { cc: "IT", lat: 41.9028, lon: 12.4964, names: ["Рим", "Rome", "Roma"] },
  { cc: "IT", lat: 45.4408, lon: 12.3155, names: ["Венеция", "Venice", "Venezia"] },
  { cc: "IT", lat: 45.4064, lon: 11.8768, names: ["Падуа", "Padua", "Padova"] },
  { cc: "IT", lat: 45.5416, lon: 10.2118, names: ["Бреша", "Brescia"] },
  { cc: "IT", lat: 45.6983, lon: 9.6773, names: ["Бергамо", "Bergamo"] },
  { cc: "IT", lat: 44.4056, lon: 8.9463, names: ["Генуа", "Genoa", "Genova"] },
  { cc: "IT", lat: 43.7696, lon: 11.2558, names: ["Флоренция", "Florence", "Firenze"] },
  { cc: "IT", lat: 40.8518, lon: 14.2681, names: ["Неапол", "Naples", "Napoli"] },
  { cc: "IT", lat: 41.1171, lon: 16.8719, names: ["Бари", "Bari"] },
  { cc: "IT", lat: 45.6495, lon: 13.7768, names: ["Триест", "Trieste"] },
  { cc: "IT", lat: 44.6471, lon: 10.9252, names: ["Модена", "Modena"] },
  { cc: "IT", lat: 44.8015, lon: 10.3279, names: ["Парма", "Parma"] },
  { cc: "IT", lat: 46.0711, lon: 13.2346, names: ["Удине", "Udine"] },
  { cc: "IT", lat: 45.6669, lon: 12.243, names: ["Тревизо", "Treviso"] },
  { cc: "IT", lat: 45.5455, lon: 11.5354, names: ["Виченца", "Vicenza"] },
  // Netherlands, Belgium, Luxembourg
  { cc: "NL", lat: 52.3676, lon: 4.9041, names: ["Амстердам", "Amsterdam"] },
  { cc: "NL", lat: 51.9244, lon: 4.4777, names: ["Ротердам", "Rotterdam"] },
  { cc: "NL", lat: 52.0907, lon: 5.1214, names: ["Утрехт", "Utrecht"] },
  { cc: "NL", lat: 51.4416, lon: 5.4697, names: ["Айндховен", "Eindhoven"] },
  { cc: "NL", lat: 52.0705, lon: 4.3007, names: ["Хага", "The Hague", "Den Haag"] },
  { cc: "NL", lat: 51.5555, lon: 5.0913, names: ["Тилбург", "Tilburg"] },
  { cc: "NL", lat: 51.5719, lon: 4.7683, names: ["Бреда", "Breda"] },
  { cc: "NL", lat: 51.3704, lon: 6.1724, names: ["Венло", "Venlo"] },
  { cc: "NL", lat: 51.8126, lon: 5.8372, names: ["Неймеген", "Nijmegen"] },
  { cc: "NL", lat: 51.9851, lon: 5.8987, names: ["Арнем", "Arnhem"] },
  { cc: "NL", lat: 53.2194, lon: 6.5665, names: ["Гронинген", "Groningen"] },
  { cc: "BE", lat: 50.8503, lon: 4.3517, names: ["Брюксел", "Brussels", "Bruxelles", "Brussel"] },
  { cc: "BE", lat: 51.2194, lon: 4.4025, names: ["Антверпен", "Antwerp", "Antwerpen"] },
  { cc: "BE", lat: 51.0543, lon: 3.7174, names: ["Гент", "Ghent", "Gent"] },
  { cc: "BE", lat: 50.6326, lon: 5.5797, names: ["Лиеж", "Liège"] },
  { cc: "BE", lat: 51.2093, lon: 3.2247, names: ["Брюж", "Bruges", "Brugge"] },
  { cc: "BE", lat: 51.3333, lon: 3.2, names: ["Зебрюге", "Zeebrugge"] },
  { cc: "BE", lat: 50.4108, lon: 4.4446, names: ["Шарлероа", "Charleroi"] },
  { cc: "BE", lat: 50.8798, lon: 4.7005, names: ["Льовен", "Leuven"] },
  { cc: "LU", lat: 49.6116, lon: 6.1319, names: ["Люксембург", "Luxembourg"] },
  // France
  { cc: "FR", lat: 48.8566, lon: 2.3522, names: ["Париж", "Paris"] },
  { cc: "FR", lat: 45.764, lon: 4.8357, names: ["Лион", "Lyon"] },
  { cc: "FR", lat: 48.5734, lon: 7.7521, names: ["Страсбург", "Strasbourg"] },
  { cc: "FR", lat: 43.2965, lon: 5.3698, names: ["Марсилия", "Marseille"] },
  { cc: "FR", lat: 50.6292, lon: 3.0573, names: ["Лил", "Lille"] },
  { cc: "FR", lat: 43.7102, lon: 7.262, names: ["Ница", "Nice"] },
  { cc: "FR", lat: 43.6047, lon: 1.4442, names: ["Тулуза", "Toulouse"] },
  { cc: "FR", lat: 44.8378, lon: -0.5792, names: ["Бордо", "Bordeaux"] },
  { cc: "FR", lat: 47.2184, lon: -1.5536, names: ["Нант", "Nantes"] },
  { cc: "FR", lat: 47.7508, lon: 7.3359, names: ["Мюлуз", "Mulhouse"] },
  { cc: "FR", lat: 49.1193, lon: 6.1757, names: ["Мец", "Metz"] },
  { cc: "FR", lat: 48.6921, lon: 6.1844, names: ["Нанси", "Nancy"] },
  { cc: "FR", lat: 45.1885, lon: 5.7245, names: ["Гренобъл", "Grenoble"] },
  { cc: "FR", lat: 47.322, lon: 5.0415, names: ["Дижон", "Dijon"] },
  { cc: "FR", lat: 49.2583, lon: 4.0317, names: ["Реймс", "Reims"] },
  { cc: "FR", lat: 49.4944, lon: 0.1079, names: ["Хавър", "Le Havre"] },
  { cc: "FR", lat: 50.9513, lon: 1.8587, names: ["Кале", "Calais"] },
  // Central and Eastern Europe
  { cc: "HU", lat: 47.4979, lon: 19.0402, names: ["Будапеща", "Budapest"] },
  { cc: "HU", lat: 46.253, lon: 20.1414, names: ["Сегед", "Szeged"] },
  { cc: "HU", lat: 47.5316, lon: 21.6273, names: ["Дебрецен", "Debrecen"] },
  { cc: "HU", lat: 46.0727, lon: 18.2323, names: ["Печ", "Pécs"] },
  { cc: "HU", lat: 47.6875, lon: 17.6504, names: ["Дьор", "Győr"] },
  { cc: "CZ", lat: 50.0755, lon: 14.4378, names: ["Прага", "Prague", "Praha"] },
  { cc: "CZ", lat: 49.1951, lon: 16.6068, names: ["Бърно", "Brno"] },
  { cc: "CZ", lat: 49.8209, lon: 18.2625, names: ["Острава", "Ostrava"] },
  { cc: "CZ", lat: 49.7384, lon: 13.3736, names: ["Пилзен", "Plzeň", "Pilsen"] },
  { cc: "SK", lat: 48.1486, lon: 17.1077, names: ["Братислава", "Bratislava"] },
  { cc: "SK", lat: 48.7164, lon: 21.2611, names: ["Кошице", "Košice"] },
  { cc: "SK", lat: 49.2232, lon: 18.7394, names: ["Жилина", "Žilina"] },
  { cc: "PL", lat: 52.2297, lon: 21.0122, names: ["Варшава", "Warsaw", "Warszawa"] },
  { cc: "PL", lat: 50.0647, lon: 19.945, names: ["Краков", "Kraków", "Cracow"] },
  { cc: "PL", lat: 51.1079, lon: 17.0385, names: ["Вроцлав", "Wrocław"] },
  { cc: "PL", lat: 52.4064, lon: 16.9252, names: ["Познан", "Poznań"] },
  { cc: "PL", lat: 54.352, lon: 18.6466, names: ["Гданск", "Gdańsk"] },
  { cc: "PL", lat: 51.7592, lon: 19.456, names: ["Лодз", "Łódź"] },
  { cc: "PL", lat: 50.2649, lon: 19.0238, names: ["Катовице", "Katowice"] },
  { cc: "PL", lat: 53.4285, lon: 14.5528, names: ["Шчечин", "Szczecin"] },
  { cc: "RO", lat: 44.4268, lon: 26.1025, names: ["Букурещ", "Bucharest", "București"] },
  { cc: "RO", lat: 46.7712, lon: 23.6236, names: ["Клуж-Напока", "Клуж", "Cluj-Napoca", "Cluj"] },
  { cc: "RO", lat: 45.7489, lon: 21.2087, names: ["Тимишоара", "Timișoara"] },
  { cc: "RO", lat: 47.1585, lon: 27.6014, names: ["Яш", "Iași"] },
  { cc: "RO", lat: 44.1598, lon: 28.6348, names: ["Констанца", "Constanța"] },
  { cc: "RO", lat: 45.6427, lon: 25.5887, names: ["Брашов", "Brașov"] },
  { cc: "RO", lat: 44.3302, lon: 23.7949, names: ["Крайова", "Craiova"] },
  { cc: "RO", lat: 43.9037, lon: 25.9699, names: ["Гюргево", "Giurgiu"] },
  { cc: "RO", lat: 46.1866, lon: 21.3123, names: ["Арад", "Arad"] },
  { cc: "RO", lat: 44.9367, lon: 26.0129, names: ["Плоещ", "Ploiești"] },
  { cc: "RO", lat: 44.8565, lon: 24.8692, names: ["Питещ", "Питещи", "Pitești"] },
  { cc: "RO", lat: 47.0465, lon: 21.9189, names: ["Орадя", "Oradea"] },
  { cc: "RO", lat: 45.7983, lon: 24.1256, names: ["Сибиу", "Sibiu"] },
  // Western Balkans, Slovenia, Croatia, Greece
  { cc: "RS", lat: 44.7866, lon: 20.4489, names: ["Белград", "Belgrade", "Beograd"] },
  { cc: "RS", lat: 43.3209, lon: 21.8958, names: ["Ниш", "Niš"] },
  { cc: "RS", lat: 45.2671, lon: 19.8335, names: ["Нови Сад", "Novi Sad"] },
  { cc: "RS", lat: 46.1003, lon: 19.6658, names: ["Суботица", "Subotica"] },
  { cc: "RS", lat: 44.0128, lon: 20.9114, names: ["Крагуевац", "Kragujevac"] },
  { cc: "HR", lat: 45.815, lon: 15.9819, names: ["Загреб", "Zagreb"] },
  { cc: "HR", lat: 43.5081, lon: 16.4402, names: ["Сплит", "Split"] },
  { cc: "HR", lat: 45.3271, lon: 14.4422, names: ["Риека", "Rijeka"] },
  { cc: "HR", lat: 45.555, lon: 18.6955, names: ["Осиек", "Osijek"] },
  { cc: "SI", lat: 46.0569, lon: 14.5058, names: ["Любляна", "Ljubljana"] },
  { cc: "SI", lat: 46.5547, lon: 15.6459, names: ["Марибор", "Maribor"] },
  { cc: "SI", lat: 45.5481, lon: 13.7302, names: ["Копер", "Koper"] },
  { cc: "MK", lat: 41.9981, lon: 21.4254, names: ["Скопие", "Skopje"] },
  { cc: "MK", lat: 41.0297, lon: 21.3347, names: ["Битоля", "Bitola"] },
  { cc: "MK", lat: 41.1231, lon: 20.8016, names: ["Охрид", "Ohrid"] },
  { cc: "MK", lat: 41.4375, lon: 22.6431, names: ["Струмица", "Strumica"] },
  { cc: "BA", lat: 43.8563, lon: 18.4131, names: ["Сараево", "Sarajevo"] },
  { cc: "BA", lat: 44.7722, lon: 17.191, names: ["Баня Лука", "Banja Luka"] },
  { cc: "BA", lat: 43.3438, lon: 17.8078, names: ["Мостар", "Mostar"] },
  { cc: "ME", lat: 42.4304, lon: 19.2594, names: ["Подгорица", "Podgorica"] },
  { cc: "ME", lat: 42.0931, lon: 19.1003, names: ["Бар", "Bar"] },
  { cc: "AL", lat: 41.3275, lon: 19.8187, names: ["Тирана", "Tirana", "Tiranë"] },
  { cc: "AL", lat: 41.3231, lon: 19.4414, names: ["Дуръс", "Durrës", "Durres"] },
  { cc: "GR", lat: 37.9838, lon: 23.7275, names: ["Атина", "Athens", "Athina"] },
  { cc: "GR", lat: 40.6401, lon: 22.9444, names: ["Солун", "Thessaloniki", "Солуна"] },
  { cc: "GR", lat: 38.2466, lon: 21.7346, names: ["Патра", "Patras"] },
  { cc: "GR", lat: 39.639, lon: 22.4191, names: ["Лариса", "Larissa"] },
  { cc: "GR", lat: 40.9396, lon: 24.4069, names: ["Кавала", "Kavala"] },
  { cc: "GR", lat: 40.8457, lon: 25.8738, names: ["Александруполис", "Alexandroupoli", "Alexandroupolis"] },
  { cc: "GR", lat: 41.1349, lon: 24.888, names: ["Ксанти", "Xanthi"] },
  { cc: "GR", lat: 41.0856, lon: 23.5484, names: ["Серес", "Serres"] },
  { cc: "GR", lat: 39.5036, lon: 20.265, names: ["Игуменица", "Igoumenitsa"] },
  // Switzerland, Liechtenstein
  { cc: "CH", lat: 47.3769, lon: 8.5417, names: ["Цюрих", "Zurich", "Zürich"] },
  { cc: "CH", lat: 46.2044, lon: 6.1432, names: ["Женева", "Geneva", "Genève"] },
  { cc: "CH", lat: 47.5596, lon: 7.5886, names: ["Базел", "Basel"] },
  { cc: "CH", lat: 46.948, lon: 7.4474, names: ["Берн", "Bern"] },
  { cc: "CH", lat: 46.5197, lon: 6.6323, names: ["Лозана", "Lausanne"] },
  { cc: "LI", lat: 47.141, lon: 9.5209, names: ["Вадуц", "Vaduz"] },
  // North and West
  { cc: "DK", lat: 55.6761, lon: 12.5683, names: ["Копенхаген", "Copenhagen", "København"] },
  { cc: "DK", lat: 56.1629, lon: 10.2039, names: ["Орхус", "Aarhus"] },
  { cc: "SE", lat: 59.3293, lon: 18.0686, names: ["Стокхолм", "Stockholm"] },
  { cc: "SE", lat: 57.7089, lon: 11.9746, names: ["Гьотеборг", "Gothenburg", "Göteborg"] },
  { cc: "SE", lat: 55.605, lon: 13.0038, names: ["Малмьо", "Malmö"] },
  { cc: "NO", lat: 59.9139, lon: 10.7522, names: ["Осло", "Oslo"] },
  { cc: "FI", lat: 60.1699, lon: 24.9384, names: ["Хелзинки", "Helsinki"] },
  { cc: "EE", lat: 59.437, lon: 24.7536, names: ["Талин", "Tallinn"] },
  { cc: "LV", lat: 56.9496, lon: 24.1052, names: ["Рига", "Riga"] },
  { cc: "LT", lat: 54.6872, lon: 25.2797, names: ["Вилнюс", "Vilnius"] },
  { cc: "LT", lat: 54.8985, lon: 23.9036, names: ["Каунас", "Kaunas"] },
  { cc: "GB", lat: 51.5074, lon: -0.1278, names: ["Лондон", "London"] },
  { cc: "GB", lat: 52.4862, lon: -1.8904, names: ["Бирмингам", "Birmingham"] },
  { cc: "GB", lat: 53.4808, lon: -2.2426, names: ["Манчестър", "Manchester"] },
  { cc: "GB", lat: 51.1279, lon: 1.3134, names: ["Дувър", "Dover"] },
  { cc: "IE", lat: 53.3498, lon: -6.2603, names: ["Дъблин", "Dublin"] },
  { cc: "ES", lat: 40.4168, lon: -3.7038, names: ["Мадрид", "Madrid"] },
  { cc: "ES", lat: 41.3874, lon: 2.1686, names: ["Барселона", "Barcelona"] },
  { cc: "ES", lat: 39.4699, lon: -0.3763, names: ["Валенсия", "Valencia"] },
  { cc: "PT", lat: 38.7223, lon: -9.1393, names: ["Лисабон", "Lisbon", "Lisboa"] },
  { cc: "PT", lat: 41.1579, lon: -8.6291, names: ["Порто", "Porto"] },
  { cc: "CY", lat: 35.1856, lon: 33.3823, names: ["Никозия", "Nicosia"] },
  { cc: "MT", lat: 35.8989, lon: 14.5146, names: ["Валета", "Valletta"] },
  { cc: "IS", lat: 64.1466, lon: -21.9426, names: ["Рейкявик", "Reykjavik", "Reykjavík"] },
];

/** Roughly where each supported country's traffic starts and ends, for a city the gazetteer lacks. */
const COUNTRY_CENTRES: Record<string, [number, number]> = {
  AT: [47.6, 14.1], BE: [50.7, 4.6], BG: [42.7, 25.3], HR: [45.4, 16.2], CY: [35.1, 33.2],
  CZ: [49.8, 15.5], DK: [56.0, 9.9], EE: [58.7, 25.5], FI: [61.5, 25.0], FR: [46.8, 2.6],
  DE: [51.0, 10.2], GR: [39.6, 22.2], HU: [47.2, 19.4], IE: [53.2, -7.9], IT: [43.5, 12.4],
  LV: [56.9, 24.6], LT: [55.3, 23.9], LU: [49.8, 6.1], MT: [35.9, 14.4], NL: [52.2, 5.5],
  PL: [52.1, 19.4], PT: [39.6, -8.0], RO: [45.9, 24.9], SK: [48.7, 19.5], SI: [46.1, 14.8],
  ES: [40.3, -3.7], SE: [58.5, 15.0], NO: [60.0, 9.5], CH: [46.8, 8.2], IS: [64.9, -18.6],
  LI: [47.15, 9.55], GB: [52.5, -1.5], RS: [44.0, 20.9], MK: [41.6, 21.7], BA: [44.2, 17.8],
  ME: [42.8, 19.3], AL: [41.1, 20.0],
};

/** "Велико  Търново", "veliko-tarnovo", "гр. София", "München" → one comparable key. */
export function cityKey(name: string): string {
  return name
    .trim()
    .toLowerCase()
    .replace(/^(гр\.?|град)\s+/u, "")
    .replace(/ß/g, "ss")
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .replace(/[.,'"’`()-]+/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

const BY_KEY = new Map<string, Place>();
for (const place of PLACES) {
  for (const name of place.names) BY_KEY.set(`${place.cc}|${cityKey(name)}`, place);
}

/** Every name the gazetteer knows a city by ("Мюнхен" → Мюнхен, Munich, München), or just the name given. */
export function cityNames(countryCode: string, city: string): readonly string[] {
  return BY_KEY.get(`${countryCode.toUpperCase()}|${cityKey(city)}`)?.names ?? [city];
}

export interface Located extends Point {
  /** False when the city is unknown and this is its country's centre. */
  exact: boolean;
}

/** Where a stop or a load end goes on the map. Unknown countries fall back to the map's middle. */
export function locate(countryCode: string, city: string): Located {
  const cc = countryCode.toUpperCase();
  const place = BY_KEY.get(`${cc}|${cityKey(city)}`);
  if (place) return { ...clampToMap(project(place.lat, place.lon)), exact: true };
  const centre = COUNTRY_CENTRES[cc];
  if (!centre) return { x: MAP_W / 2, y: MAP_H / 2, exact: false };
  // A small, stable nudge by name: two unknown cities of one country don't land on one dot.
  let hash = 0;
  for (const ch of cityKey(city)) hash = (hash * 31 + ch.charCodeAt(0)) | 0;
  const angle = ((hash >>> 0) % 360) * RAD;
  const p = project(centre[0], centre[1]);
  return { ...clampToMap({ x: p.x + Math.cos(angle) * 9, y: p.y + Math.sin(angle) * 9 }), exact: false };
}

/** The control point of a gentle arc from a to b, bowed to the left of travel. */
export function arcControl(a: Point, b: Point, bow = 0.18): Point {
  const mx = (a.x + b.x) / 2;
  const my = (a.y + b.y) / 2;
  const dx = b.x - a.x;
  const dy = b.y - a.y;
  return { x: mx + dy * bow, y: my - dx * bow };
}

export function arcPath(points: readonly Point[], bow = 0.18): string {
  if (points.length === 0) return "";
  let d = `M${points[0].x.toFixed(1)} ${points[0].y.toFixed(1)}`;
  for (let i = 1; i < points.length; i++) {
    const c = arcControl(points[i - 1], points[i], bow);
    d += ` Q${c.x.toFixed(1)} ${c.y.toFixed(1)} ${points[i].x.toFixed(1)} ${points[i].y.toFixed(1)}`;
  }
  return d;
}

/** Points along the same arcs, for working out which land dots a route passes over. */
export function sampleArc(points: readonly Point[], perLeg = 14, bow = 0.18): Point[] {
  const out: Point[] = [];
  for (let i = 1; i < points.length; i++) {
    const a = points[i - 1];
    const b = points[i];
    const c = arcControl(a, b, bow);
    for (let s = 0; s <= perLeg; s++) {
      const t = s / perLeg;
      const u = 1 - t;
      out.push({ x: u * u * a.x + 2 * u * t * c.x + t * t * b.x, y: u * u * a.y + 2 * u * t * c.y + t * t * b.y });
    }
  }
  return out;
}

export interface ViewBox {
  x: number;
  y: number;
  w: number;
  h: number;
}

/**
 * The part of the map that holds every point, padded, at the given width-to-height ratio, never
 * smaller than minWidth units and never past the map's edges.
 */
export function fitView(points: readonly Point[], aspect: number, pad = 34, minWidth = 230): ViewBox {
  if (points.length === 0) {
    // The corridor these carriers run: the Low Countries to the Black Sea.
    return fitView([project(52.4, 4.0), project(41.5, 28.5)], aspect, pad, minWidth);
  }
  let minX = Infinity;
  let minY = Infinity;
  let maxX = -Infinity;
  let maxY = -Infinity;
  for (const p of points) {
    minX = Math.min(minX, p.x);
    minY = Math.min(minY, p.y);
    maxX = Math.max(maxX, p.x);
    maxY = Math.max(maxY, p.y);
  }
  let w = Math.max(maxX - minX + pad * 2, minWidth);
  let h = Math.max(maxY - minY + pad * 2, minWidth / aspect);
  if (w / h > aspect) h = w / aspect;
  else w = h * aspect;
  if (w > MAP_W) {
    w = MAP_W;
    h = w / aspect;
  }
  if (h > MAP_H) {
    h = MAP_H;
    w = h * aspect;
  }
  const cx = (minX + maxX) / 2;
  const cy = (minY + maxY) / 2;
  const x = Math.min(Math.max(cx - w / 2, 0), MAP_W - w);
  const y = Math.min(Math.max(cy - h / 2, 0), MAP_H - h);
  return { x, y, w, h };
}
