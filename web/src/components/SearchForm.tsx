"use client";

import { useLocale, useTranslations } from "next-intl";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { Link, useRouter } from "@/i18n/navigation";
import type { Destination, Origin } from "@/lib/api/types";
import { setBudgetDraft, useBudgetDraft } from "@/lib/budget-draft";
import type { CitizenshipCode } from "@/lib/citizenship";
import { formatShort } from "@/lib/date-format";
import type { IsoDate } from "@/lib/dates";
import { toQuery, validateSearch, type FieldErrors, type TripQuery } from "@/lib/search";
import { Alert } from "./Alert";
import { FieldError } from "./FieldError";
import { Icon } from "./Icon";
import styles from "./SearchForm.module.css";
import ui from "./ui.module.css";

type Props = {
  trip: TripQuery;
  origin: Origin | null;
  destination: Destination | null;
  citizenship: CitizenshipCode | null;
  today: IsoDate;
};

type LinkField = "from" | "to" | "depart" | "return" | "citizenship";

export function SearchForm({ trip, origin, destination, citizenship, today }: Props) {
  const t = useTranslations("search");
  const tCommon = useTranslations("common");
  const tErrors = useTranslations("errors");
  const tCitizenship = useTranslations("citizenship");
  const locale = useLocale();
  const router = useRouter();
  const budget = useBudgetDraft();
  const [errors, setErrors] = useState<FieldErrors>({});
  const summary = useRef<HTMLDivElement>(null);
  const errorCount = Object.keys(errors).length;

  // A new object is set on every failed submit, so focus moves each time.
  useEffect(() => {
    if (Object.keys(errors).length) summary.current?.focus();
  }, [errors]);

  function submit(event: FormEvent) {
    event.preventDefault();
    const found = validateSearch({
      trip,
      destinationIata: destination?.iata ?? null,
      citizenship,
      budget: budget.amount,
      today,
    });
    setErrors(found);
    if (Object.keys(found).length || !destination) return;
    const { to: _, ...query } = toQuery(trip);
    router.push({ pathname: `/trip/${destination.id}`, query });
  }

  function linkField(name: LinkField, pathname: string, value: string | null) {
    const error = name === "from" ? undefined : errors[name];
    const errorId = `${name}-error`;
    return (
      <div className={ui.stack}>
        <span className={ui.label} aria-hidden="true">
          {t(name)}
        </span>
        <Link
          href={{ pathname, query: toQuery(trip) }}
          className={`${styles.field} ${error ? styles.invalid : ""}`}
          aria-label={tCommon("change", { label: t(name), value: value ?? t("choose") })}
          aria-describedby={error ? errorId : undefined}
        >
          <span>{value ?? t("choose")}</span>
          <Icon name="down" />
        </Link>
        {error && <FieldError id={errorId}>{tErrors(error)}</FieldError>}
        {name === "citizenship" && <p className={ui.hint}>{t("citizenshipHint")}</p>}
      </div>
    );
  }

  return (
    <form className={styles.form} onSubmit={submit} noValidate aria-label={t("formLabel")}>
      {errorCount > 0 && (
        <Alert ref={summary} tone="risk" title={tErrors("summary", { count: errorCount })}>
          {tErrors("summaryHint")}
        </Alert>
      )}
      <div className={styles.row}>
        {linkField("from", "/from", origin ? `${origin.city}, ${origin.country}` : trip.from)}
        {linkField("to", "/to", destination && `${destination.city}, ${destination.country}`)}
        <div className={styles.dates}>
          {linkField("depart", "/dates", trip.depart && formatShort(trip.depart, locale))}
          {linkField("return", "/dates", trip.return && formatShort(trip.return, locale))}
        </div>
      </div>
      <div className={`${styles.row} ${styles.details}`}>
        {linkField("citizenship", "/settings", citizenship && tCitizenship(citizenship))}
        <div className={ui.stack}>
          <label htmlFor="budget" className={ui.label}>
            {t("budget")}
          </label>
          {/* No `name`: the budget must never be submitted into a URL. */}
          <input
            id="budget"
            className={ui.input}
            inputMode="decimal"
            autoComplete="off"
            value={budget.amount}
            onChange={(event) => setBudgetDraft({ ...budget, amount: event.target.value })}
            aria-invalid={errors.budget ? true : undefined}
            aria-describedby={errors.budget ? "budget-error budget-hint" : "budget-hint"}
          />
          {errors.budget && <FieldError id="budget-error">{tErrors(errors.budget)}</FieldError>}
          <p id="budget-hint" className={ui.hint}>
            {t("budgetHint")}
          </p>
        </div>
        <fieldset className={ui.fieldset}>
          <legend className={ui.label}>{t("scope")}</legend>
          <div className={styles.options}>
            {(["wholeTrip", "ticketOnly"] as const).map((mode) => (
              <label key={mode} className={styles.option}>
                <input
                  type="radio"
                  name="budget-mode"
                  checked={budget.mode === mode}
                  onChange={() => setBudgetDraft({ ...budget, mode })}
                />
                {t(mode)}
              </label>
            ))}
          </div>
        </fieldset>
        <div className={styles.submit}>
          <button type="submit" className={ui.button}>
            {t("submit")}
          </button>
        </div>
      </div>
      <p className={ui.hint}>{t("privacy")}</p>
    </form>
  );
}
