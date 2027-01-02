import { useTranslations } from "next-intl";
import ui from "../ui.module.css";

type Props = {
  visaCostIncluded: boolean;
  visaServiceFeeIncluded: boolean | null;
  insuranceCostIncluded: boolean | null;
  localFeesIncluded?: boolean | null;
};

/** Says what a total leaves out, so that it never looks complete when it is not. */
export function CostNotes({
  visaCostIncluded,
  visaServiceFeeIncluded,
  insuranceCostIncluded,
  localFeesIncluded,
}: Props) {
  const t = useTranslations("costs");
  const notes = [
    !visaCostIncluded && t("visaExcluded"),
    visaServiceFeeIncluded === false && t("visaServiceFeeExcluded"),
    insuranceCostIncluded === false && t("insuranceExcluded"),
    localFeesIncluded === false && t("localFeesExcluded"),
  ].filter(Boolean);
  return notes.length ? <p className={ui.hint}>{notes.join(" ")}</p> : null;
}
