"use client";

import { useLocale, useTranslations } from "next-intl";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { Link, useRouter } from "@/i18n/navigation";
import type { Destination, Origin } from "@/lib/api/types";
import { setBudgetDraft, useBudgetDraft } from "@/lib/budget-draft";
import type { CitizenshipCode } from "@/lib/citizenship";
import { formatShort } from "@/lib/date-format";
import type { IsoDate } from "@/lib/dates";
import { ANYWHERE, toQuery, validateSearch, type FieldErrors, type TripQuery } from "@/lib/search";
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
  const isSurprise = trip.mode === "surprise";
  const isAnywhere = trip.to === ANYWHERE;
  const errorCount = Object.keys(errors).length;

  // A new object is set on every failed submit, so focus moves each time.
  useEffect(() => {
    if (Object.keys(errors).length) summary.current?.focus();
  }, [errors]);

  function submit(event: FormEvent) {
    event.preventDefault();
    const found = validateSearch({
      trip,
      destinationIata: isAnywhere ? ANYWHERE : (destination?.iata ?? null),
      budget: budget.amount,
      today,
    });
    if (isSurprise) {
      delete found.to;
      if (!citizenship) found.citizenship = "citizenshipRequired";
      if (!budget.amount.trim()) found.budget = "budgetRequired";
    }
    setErrors(found);
    if (Object.keys(found).length) return;
    if (isSurprise) {
      setBudgetDraft({ ...budget, mode: "wholeTrip" });
      return router.push({ pathname: "/surprise", query: toQuery({ ...trip, to: null, mode: undefined }) });
    }
    if (isAnywhere) return router.push({ pathname: "/anywhere", query: toQuery({ ...trip, to: null }) });
    if (destination) router.push({ pathname: `/trip/${destination.id}`, query: toQuery({ ...trip, to: null }) });
  }

  function linkField(name: LinkField, pathname: string, value: string | null) {
    const error = name === "from" ? undefined : errors[name];
    const errorId = `${name}-error`;
    const label = t(name === "citizenship" && isSurprise ? "citizenshipLabel" : name);
    return (
      <div className={ui.stack}>
        <span className={ui.label} aria-hidden="true">
          {label}
        </span>
        <Link
          href={{ pathname, query: toQuery(trip) }}
          className={`${styles.field} ${error ? styles.invalid : ""}`}
          aria-label={tCommon("change", { label, value: value ?? t("choose") })}
          aria-describedby={error ? errorId : undefined}
        >
          <span>{value ?? t("choose")}</span>
          <Icon name="down" />
        </Link>
        {error && <FieldError id={errorId}>{tErrors(error)}</FieldError>}
        {name === "citizenship" && <p className={ui.hint}>{t(isSurprise ? "surpriseVisaHint" : "citizenshipHint")}</p>}
      </div>
    );
  }

  return (
    <form className={`${styles.form} ${isSurprise ? styles.surprise : ""}`} onSubmit={submit} noValidate aria-label={t("formLabel")}>
      <nav className={styles.tabs} aria-label={t("kind")}>
        {([undefined, "surprise"] as const).map((mode) => (
          <Link
            key={mode ?? "trip"}
            href={{ pathname: "/", query: toQuery({ ...trip, mode }) }}
            aria-current={trip.mode === mode ? "page" : undefined}
          >
            {t(mode ?? "tripTab")}
          </Link>
        ))}
      </nav>
      {errorCount > 0 && (
        <Alert ref={summary} tone="risk" title={tErrors("summary", { count: errorCount })}>
          {tErrors("summaryHint")}
        </Alert>
      )}
      <div className={styles.row}>
        {linkField("from", "/from", origin ? `${origin.city}, ${origin.country}` : trip.from)}
        {!isSurprise &&
          linkField(
            "to",
            "/to",
            isAnywhere ? t("anywhere") : destination && `${destination.city}, ${destination.country}`,
          )}
        <div className={styles.dates}>
          {linkField("depart", "/dates", trip.depart && formatShort(trip.depart, locale))}
          {linkField("return", "/dates", trip.return && formatShort(trip.return, locale))}
        </div>
      </div>
      <div className={`${styles.row} ${styles.details}`}>
        {linkField("citizenship", "/settings", citizenship && tCitizenship(citizenship))}
        <div className={ui.stack}>
          <label htmlFor="budget" className={ui.label}>
            {t(isSurprise ? "budgetLabel" : "budget")}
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
            {t(isSurprise ? "surpriseBudgetHint" : "budgetHint")}
          </p>
        </div>
        {!isSurprise && (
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
        )}
        <div className={styles.submit}>
          <button type="submit" className={ui.button}>
            {t(isSurprise ? "surpriseSubmit" : "submit")}
          </button>
        </div>
      </div>
      <p className={ui.hint}>{t("privacy")}</p>
    </form>
  );
}
