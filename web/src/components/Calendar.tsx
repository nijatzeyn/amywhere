"use client";

import { useLocale, useTranslations } from "next-intl";
import { useState } from "react";
import { useRouter } from "@/i18n/navigation";
import { dateNames, formatLong, formatMonth, formatWithWeekday } from "@/lib/date-format";
import {
  addDays,
  addMonths,
  daysOfMonth,
  lastDepartureDay,
  MAX_TRIP_DAYS,
  splitDate,
  startOfMonth,
  tripDays,
  weekdayIndex,
  type IsoDate,
} from "@/lib/dates";
import { toQuery, type TripQuery } from "@/lib/search";
import { FieldError } from "./FieldError";
import styles from "./Calendar.module.css";
import ui from "./ui.module.css";

export function Calendar({ trip, today }: { trip: TripQuery; today: IsoDate }) {
  const t = useTranslations("dates");
  const tSearch = useTranslations("search");
  const tErrors = useTranslations("errors");
  const tCommon = useTranslations("common");
  const locale = useLocale();
  const router = useRouter();

  const lastDepart = lastDepartureDay(today);
  const initialDepart = trip.depart && trip.depart >= today && trip.depart <= lastDepart ? trip.depart : null;
  const [depart, setDepart] = useState(initialDepart);
  const [back, setBack] = useState(initialDepart && trip.return && trip.return >= initialDepart ? trip.return : null);
  const [month, setMonth] = useState(startOfMonth(initialDepart ?? today));
  const [error, setError] = useState<string | null>(null);

  const pickingReturn = Boolean(depart && !back);
  const lastDay = depart && pickingReturn ? addDays(depart, MAX_TRIP_DAYS - 1) : lastDepart;
  const lastMonth = startOfMonth(lastDay > lastDepart ? lastDay : lastDepart);

  function pick(day: IsoDate) {
    setError(null);
    if (!depart || back || day < depart) {
      setDepart(day);
      setBack(null);
    } else if (tripDays(depart, day) > MAX_TRIP_DAYS) {
      setError(tErrors("tripTooLong"));
    } else {
      setBack(day);
    }
  }

  function submit() {
    if (!depart || !back) return setError(t("bothRequired"));
    if (tripDays(depart, back) > MAX_TRIP_DAYS) return setError(tErrors("tripTooLong"));
    router.push({ pathname: "/", query: toQuery({ ...trip, depart, return: back }) });
  }

  function dayLabel(day: IsoDate) {
    const date = formatLong(day, locale);
    if (day === depart) return t("departDay", { date });
    if (day === back) return t("returnDay", { date });
    return date;
  }

  const summary = (label: string, date: IsoDate | null) => (
    <p>
      {label}
      <strong>{date ? formatWithWeekday(date, locale) : tSearch("choose")}</strong>
    </p>
  );

  return (
    <>
      <div className={styles.pair}>
        {summary(tSearch("depart"), depart)}
        {summary(tSearch("return"), back)}
      </div>
      <div className={styles.pair}>
        {month > startOfMonth(today) ? (
          <button
            type="button"
            className={`${ui.button} ${ui.secondary}`}
            onClick={() => setMonth(addMonths(month, -1))}
          >
            {t("previousMonth")}
          </button>
        ) : (
          <span />
        )}
        {month < lastMonth && (
          <button
            type="button"
            className={`${ui.button} ${ui.secondary}`}
            onClick={() => setMonth(addMonths(month, 1))}
          >
            {t("nextMonth")}
          </button>
        )}
      </div>
      <h2 id="month" className={styles.month} aria-live="polite">
        {formatMonth(month, locale)}
      </h2>
      <div className={styles.grid} role="group" aria-labelledby="month">
        {dateNames[locale].weekdaysShort.map((name) => (
          <span key={name} className={styles.weekday} aria-hidden="true">
            {name}
          </span>
        ))}
        {daysOfMonth(month).map((day, index) => {
          const isEnd = day === depart || day === back;
          const inRange = Boolean(depart && back && day > depart && day < back);
          return (
            <button
              key={day}
              type="button"
              className={`${styles.day} ${isEnd ? styles.end : inRange ? styles.inRange : ""}`}
              style={index === 0 ? { gridColumnStart: weekdayIndex(day) + 1 } : undefined}
              disabled={day < today || (day > lastDepart && day > lastDay)}
              aria-pressed={isEnd || inRange}
              aria-label={dayLabel(day)}
              onClick={() => pick(day)}
            >
              {splitDate(day).day}
            </button>
          );
        })}
      </div>
      <div className={ui.stack} role="status">
        {depart && back && (
          <strong>{tCommon("daysNights", { days: tripDays(depart, back), nights: tripDays(depart, back) - 1 })}</strong>
        )}
        {error && <FieldError id="dates-error">{error}</FieldError>}
      </div>
      <button type="button" className={ui.button} onClick={submit}>
        {t("submit")}
      </button>
      <p className={ui.hint}>{t("hint")}</p>
    </>
  );
}
