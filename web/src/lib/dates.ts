/** Calendar dates are plain `YYYY-MM-DD` strings, never local-time Date objects. */
export type IsoDate = string;

export const MAX_TRIP_DAYS = 30;
const MAX_MONTHS_AHEAD = 11;

const DAY_MS = 86_400_000;
const toUtc = (date: IsoDate) => Date.parse(`${date}T00:00:00Z`);

export function isIsoDate(value: unknown): value is IsoDate {
  if (typeof value !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const time = toUtc(value);
  return !Number.isNaN(time) && new Date(time).toISOString().slice(0, 10) === value;
}

/** "Today" is always the Baku calendar day, wherever the traveller or server is. */
export function todayInBaku(now = new Date()): IsoDate {
  const parts = new Intl.DateTimeFormat("en-US", {
    timeZone: "Asia/Baku",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).formatToParts(now);
  const get = (type: string) => parts.find((part) => part.type === type)?.value;
  return `${get("year")}-${get("month")}-${get("day")}`;
}

export const addDays = (date: IsoDate, days: number): IsoDate =>
  new Date(toUtc(date) + days * DAY_MS).toISOString().slice(0, 10);

/** Both travel days count, so nights = days - 1. */
export const tripDays = (departOn: IsoDate, returnOn: IsoDate) =>
  Math.round((toUtc(returnOn) - toUtc(departOn)) / DAY_MS) + 1;

/** Monday = 0. */
export const weekdayIndex = (date: IsoDate) => (new Date(toUtc(date)).getUTCDay() + 6) % 7;

export const splitDate = (date: IsoDate) => {
  const [year = 0, month = 1, day = 1] = date.split("-").map(Number);
  return { year, month: month - 1, day };
};

export const startOfMonth = (date: IsoDate): IsoDate => `${date.slice(0, 7)}-01`;

export function addMonths(date: IsoDate, months: number): IsoDate {
  const { year, month } = splitDate(date);
  return new Date(Date.UTC(year, month + months, 1)).toISOString().slice(0, 10);
}

/** Airlines do not sell further ahead. Like the API, 31 March + 11 months is the last day of February. */
export function lastDepartureDay(today: IsoDate): IsoDate {
  const month = addMonths(today, MAX_MONTHS_AHEAD);
  const lastDay = addDays(addMonths(month, 1), -1);
  const sameDay = addDays(month, splitDate(today).day - 1);
  return sameDay < lastDay ? sameDay : lastDay;
}

export function daysOfMonth(monthStart: IsoDate): IsoDate[] {
  const days: IsoDate[] = [];
  for (let day = monthStart; day.slice(0, 7) === monthStart.slice(0, 7); day = addDays(day, 1)) days.push(day);
  return days;
}
