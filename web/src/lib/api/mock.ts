import { addDays, todayInBaku } from "../dates";
import { matchesName } from "../search";
import type { Destination, Locale, Origin, TripIdeas, VisaRequirement } from "./types";

type Names = Record<Locale, string>;
const n = (az: string, ru: string, en: string, tr: string): Names => ({ az, ru, en, tr });

const countries: Record<string, Names> = {
  AE: n("BƏƏ", "ОАЭ", "UAE", "BAE"),
  AZ: n("Azərbaycan", "Азербайджан", "Azerbaijan", "Azerbaycan"),
  BE: n("Belçika", "Бельгия", "Belgium", "Belçika"),
  CN: n("Çin", "Китай", "China", "Çin"),
  DE: n("Almaniya", "Германия", "Germany", "Almanya"),
  EG: n("Misir", "Египет", "Egypt", "Mısır"),
  ES: n("İspaniya", "Испания", "Spain", "İspanya"),
  FR: n("Fransa", "Франция", "France", "Fransa"),
  GB: n("Böyük Britaniya", "Великобритания", "United Kingdom", "Birleşik Krallık"),
  GE: n("Gürcüstan", "Грузия", "Georgia", "Gürcistan"),
  HU: n("Macarıstan", "Венгрия", "Hungary", "Macaristan"),
  IT: n("İtaliya", "Италия", "Italy", "İtalya"),
  JP: n("Yaponiya", "Япония", "Japan", "Japonya"),
  RU: n("Rusiya", "Россия", "Russia", "Rusya"),
  SK: n("Slovakiya", "Словакия", "Slovakia", "Slovakya"),
  TR: n("Türkiyə", "Турция", "Türkiye", "Türkiye"),
  UZ: n("Özbəkistan", "Узбекистан", "Uzbekistan", "Özbekistan"),
};

const destinationRows: [id: string, country: string, iata: string, city: Names][] = [
  ["tbilisi", "GE", "TBS", n("Tbilisi", "Тбилиси", "Tbilisi", "Tiflis")],
  ["istanbul", "TR", "IST", n("İstanbul", "Стамбул", "Istanbul", "İstanbul")],
  ["dubai", "AE", "DXB", n("Dubay", "Дубай", "Dubai", "Dubai")],
  ["tashkent", "UZ", "TAS", n("Daşkənd", "Ташкент", "Tashkent", "Taşkent")],
  ["cairo", "EG", "CAI", n("Qahirə", "Каир", "Cairo", "Kahire")],
  ["beijing", "CN", "BJS", n("Pekin", "Пекин", "Beijing", "Pekin")],
  ["tokyo", "JP", "TYO", n("Tokio", "Токио", "Tokyo", "Tokyo")],
  ["berlin", "DE", "BER", n("Berlin", "Берлин", "Berlin", "Berlin")],
  ["paris", "FR", "PAR", n("Paris", "Париж", "Paris", "Paris")],
  ["venice", "IT", "VCE", n("Venesiya", "Венеция", "Venice", "Venedik")],
  ["rome", "IT", "ROM", n("Roma", "Рим", "Rome", "Roma")],
  ["brussels", "BE", "BRU", n("Brüssel", "Брюссель", "Brussels", "Brüksel")],
  ["budapest", "HU", "BUD", n("Budapeşt", "Будапешт", "Budapest", "Budapeşte")],
  ["bratislava", "SK", "BTS", n("Bratislava", "Братислава", "Bratislava", "Bratislava")],
];

const originRows: [country: string, iata: string, city: Names][] = [
  ["AZ", "BAK", n("Bakı", "Баку", "Baku", "Bakü")],
  ["AZ", "KVD", n("Gəncə", "Гянджа", "Ganja", "Gence")],
  ["AZ", "NAJ", n("Naxçıvan", "Нахичевань", "Nakhchivan", "Nahçıvan")],
  ["GE", "TBS", n("Tbilisi", "Тбилиси", "Tbilisi", "Tiflis")],
  ["TR", "IST", n("İstanbul", "Стамбул", "Istanbul", "İstanbul")],
  ["RU", "MOW", n("Moskva", "Москва", "Moscow", "Moskova")],
  ["GB", "LON", n("London", "Лондон", "London", "Londra")],
  ["ES", "BCN", n("Barselona", "Барселона", "Barcelona", "Barselona")],
];

const countryName = (code: string, locale: Locale) => countries[code]?.[locale] ?? code;

export const destinations = (locale: Locale): Destination[] =>
  destinationRows.map(([id, countryCode, iata, city]) => ({
    id,
    countryCode,
    iata,
    city: city[locale],
    country: countryName(countryCode, locale),
    image: null,
  }));

export const origins = (query: string, locale: Locale): Origin[] =>
  originRows
    .filter(([countryCode, iata, city]) =>
      matchesName(query, [iata, ...Object.values(city), ...Object.values(countries[countryCode] ?? {})]),
    )
    .map(([countryCode, iata, city]) => ({
      iata,
      city: city[locale],
      countryCode,
      country: countryName(countryCode, locale),
      nameLocale: locale,
    }));

const ideaRows: [id: string, iata: string, min: number, max: number, fare: number, visa: VisaRequirement][] = [
  ["istanbul", "IST", 502, 757, 214, "none"],
  ["tbilisi", "TBS", 537, 778, 251, "none"],
  ["budapest", "BUD", 544, 789, 180, "visa"],
  ["cairo", "CAI", 716, 910, 402, "eVisa"],
];

export function tripIdeas(origin: string, citizenship: string | null): TripIdeas {
  const originSupported = ["BAK", "TBS", "IST", "MOW"].includes(origin);
  const today = todayInBaku();
  const departOn = addDays(today, 69);
  const returnOn = addDays(departOn, 3);
  const ideas = ideaRows
    .filter(([, iata]) => iata !== origin)
    .map(([destinationId, , min, max, fare, requirement]) => ({
      destinationId,
      departOn,
      returnOn,
      days: 4,
      fare: {
        departOn,
        returnOn,
        price: { amount: fare, currency: "AZN" as const },
        foundAt: today,
        outboundTransfers: 0,
        returnTransfers: 0,
      },
      total: { min, max, currency: "AZN" as const },
      visaCostIncluded: citizenship !== null,
      visaServiceFeeIncluded: null,
      insuranceCostIncluded: requirement === "visa" ? true : null,
      visa: citizenship ? { requirement, warningLevel: "none" as const } : null,
    }));
  return { originSupported, ideas: originSupported ? ideas : [] };
}
