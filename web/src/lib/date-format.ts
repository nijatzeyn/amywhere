import type { Locale } from "next-intl";
import { splitDate, weekdayIndex, type IsoDate } from "./dates";

/**
 * Date names are bundled instead of using Intl: browsers do not reliably ship
 * Azerbaijani calendar data, which gives "M01" and server/client mismatches.
 */
type Names = {
  /** Used alone, e.g. as a calendar title. */
  months: string[];
  /** Used after a day number (genitive in Russian). */
  monthsWithDay: string[];
  monthsShort: string[];
  weekdays: string[];
  weekdaysShort: string[];
};

const list = (text: string) => text.split("|");

const azMonths = list("yanvar|fevral|mart|aprel|may|iyun|iyul|avqust|sentyabr|oktyabr|noyabr|dekabr");
const enMonths = list("January|February|March|April|May|June|July|August|September|October|November|December");
const trMonths = list("Ocak|Şubat|Mart|Nisan|Mayıs|Haziran|Temmuz|Ağustos|Eylül|Ekim|Kasım|Aralık");

export const dateNames: Record<Locale, Names> = {
  az: {
    months: list("Yanvar|Fevral|Mart|Aprel|May|İyun|İyul|Avqust|Sentyabr|Oktyabr|Noyabr|Dekabr"),
    monthsWithDay: azMonths,
    monthsShort: list("yan|fev|mar|apr|may|iyn|iyl|avq|sen|okt|noy|dek"),
    weekdays: list("bazar ertəsi|çərşənbə axşamı|çərşənbə|cümə axşamı|cümə|şənbə|bazar"),
    weekdaysShort: list("B.e.|Ç.a.|Ç.|C.a.|C.|Ş.|B."),
  },
  ru: {
    months: list("Январь|Февраль|Март|Апрель|Май|Июнь|Июль|Август|Сентябрь|Октябрь|Ноябрь|Декабрь"),
    monthsWithDay: list("января|февраля|марта|апреля|мая|июня|июля|августа|сентября|октября|ноября|декабря"),
    monthsShort: list("янв.|февр.|мар.|апр.|мая|июн.|июл.|авг.|сент.|окт.|нояб.|дек."),
    weekdays: list("понедельник|вторник|среда|четверг|пятница|суббота|воскресенье"),
    weekdaysShort: list("Пн|Вт|Ср|Чт|Пт|Сб|Вс"),
  },
  en: {
    months: enMonths,
    monthsWithDay: enMonths,
    monthsShort: list("Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec"),
    weekdays: list("Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday"),
    weekdaysShort: list("Mon|Tue|Wed|Thu|Fri|Sat|Sun"),
  },
  tr: {
    months: trMonths,
    monthsWithDay: trMonths,
    monthsShort: list("Oca|Şub|Mar|Nis|May|Haz|Tem|Ağu|Eyl|Eki|Kas|Ara"),
    weekdays: list("Pazartesi|Salı|Çarşamba|Perşembe|Cuma|Cumartesi|Pazar"),
    weekdaysShort: list("Pzt|Sal|Çar|Per|Cum|Cmt|Paz"),
  },
};

/** 5 yan 2027 */
export function formatShort(date: IsoDate, locale: Locale) {
  const { year, month, day } = splitDate(date);
  return `${day} ${dateNames[locale].monthsShort[month]} ${year}`;
}

/** 5 yanvar 2027 */
export function formatLong(date: IsoDate, locale: Locale) {
  const { year, month, day } = splitDate(date);
  return `${day} ${dateNames[locale].monthsWithDay[month]} ${year}`;
}

/** 5 yanvar, çərşənbə axşamı */
export function formatWithWeekday(date: IsoDate, locale: Locale) {
  const { month, day } = splitDate(date);
  const names = dateNames[locale];
  return `${day} ${names.monthsWithDay[month]}, ${names.weekdays[weekdayIndex(date)]}`;
}

/** Yanvar 2027 */
export function formatMonth(date: IsoDate, locale: Locale) {
  const { year, month } = splitDate(date);
  return `${dateNames[locale].months[month]} ${year}`;
}

/** 9–12 mart 2027, or both dates in full when the months differ. */
export function formatRange(from: IsoDate, to: IsoDate, locale: Locale) {
  return from.slice(0, 7) === to.slice(0, 7)
    ? `${splitDate(from).day}–${formatLong(to, locale)}`
    : `${formatLong(from, locale)} – ${formatLong(to, locale)}`;
}
