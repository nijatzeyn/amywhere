import { createTranslator, type Locale } from "next-intl";
import { describe, expect, it } from "vitest";
import az from "../messages/az.json";
import en from "../messages/en.json";
import ru from "../messages/ru.json";
import tr from "../messages/tr.json";
import { dateNames, formatRange, formatShort, formatWithWeekday } from "./date-format";
import { addMonths, daysOfMonth, isIsoDate, lastDepartureDay, todayInBaku, tripDays } from "./dates";
import { matchesName, parseBudget, parseTripQuery, toQuery, validateSearch } from "./search";

describe("dates", () => {
  it("uses the Baku calendar day (UTC+4)", () => {
    expect(todayInBaku(new Date("2026-12-31T19:59:00Z"))).toBe("2026-12-31");
    expect(todayInBaku(new Date("2026-12-31T20:00:00Z"))).toBe("2027-01-01");
  });

  it("counts both travel days", () => {
    expect(tripDays("2027-01-05", "2027-01-09")).toBe(5);
    expect(tripDays("2027-01-05", "2027-01-05")).toBe(1);
    expect(tripDays("2027-03-27", "2027-03-29")).toBe(3);
  });

  it("rejects impossible dates", () => {
    expect(isIsoDate("2027-02-29")).toBe(false);
    expect(isIsoDate("2028-02-29")).toBe(true);
    expect(isIsoDate("2027-1-5")).toBe(false);
  });

  it("moves between months and years", () => {
    expect(addMonths("2026-12-01", 1)).toBe("2027-01-01");
    expect(daysOfMonth("2028-02-01")).toHaveLength(29);
  });
});

describe("departure limit", () => {
  it("is 11 calendar months, clamped to the end of a shorter month", () => {
    expect(lastDepartureDay("2027-01-01")).toBe("2027-12-01");
    expect(lastDepartureDay("2027-03-31")).toBe("2028-02-29");
    expect(lastDepartureDay("2027-10-31")).toBe("2028-09-30");
  });

  it("applies to the departure only", () => {
    const check = (depart: string, back: string) =>
      validateSearch({
        trip: { from: "BAK", to: "venice", depart, return: back },
        destinationIata: "VCE",
        citizenship: "AZ",
        budget: "",
        today: "2027-01-01",
      });
    expect(check("2027-12-01", "2027-12-20")).toEqual({});
    expect(check("2027-12-02", "2027-12-20")).toEqual({ depart: "dateTooFar" });
  });
});

describe("date names", () => {
  it.each(Object.entries(dateNames))("%s is complete", (_, names) => {
    expect([names.months, names.monthsWithDay, names.monthsShort].map((list) => list.length)).toEqual([12, 12, 12]);
    expect([names.weekdays.length, new Set(names.weekdaysShort).size]).toEqual([7, 7]);
  });

  it("formats dates", () => {
    expect(formatShort("2027-01-05", "az")).toBe("5 yan 2027");
    expect(formatWithWeekday("2027-01-05", "az")).toBe("5 yanvar, çərşənbə axşamı");
    expect(formatRange("2027-03-09", "2027-03-12", "ru")).toBe("9–12 марта 2027");
    expect(formatRange("2027-01-30", "2027-02-02", "en")).toBe("30 January 2027 – 2 February 2027");
  });
});

describe("trip query", () => {
  it("falls back safely on bad input", () => {
    expect(parseTripQuery({ from: "../x", to: "<b>", depart: "2027-02-30", return: ["a", "b"] })).toEqual({
      from: "BAK",
      to: null,
      depart: null,
      return: null,
    });
  });

  it("round-trips and drops empty values", () => {
    const query = { from: "TBS", to: "venice", depart: "2027-01-05", return: "2027-01-09" };
    expect(toQuery(parseTripQuery(query))).toEqual(query);
    expect(toQuery(parseTripQuery({}))).toEqual({ from: "BAK" });
  });
});

describe("validation", () => {
  const valid = {
    trip: { from: "BAK", to: "venice", depart: "2027-01-05", return: "2027-01-09" },
    destinationIata: "VCE",
    citizenship: "AZ",
    budget: "",
    today: "2027-01-05",
  };
  const withTrip = (trip: Partial<typeof valid.trip>) => validateSearch({ ...valid, trip: { ...valid.trip, ...trip } });

  it("accepts a trip that starts today with no budget", () => {
    expect(validateSearch(valid)).toEqual({});
  });

  it("allows 30 days but not 31", () => {
    expect(withTrip({ return: "2027-02-03" })).toEqual({});
    expect(withTrip({ return: "2027-02-04" })).toEqual({ return: "tripTooLong" });
  });

  it("reports date order, past dates and the same city", () => {
    expect(withTrip({ return: "2027-01-04" })).toEqual({ return: "returnBeforeDeparture" });
    expect(withTrip({ depart: "2027-01-04" })).toEqual({ depart: "dateInPast" });
    expect(validateSearch({ ...valid, destinationIata: "BAK" })).toEqual({ to: "sameCity" });
  });

  it("reports every missing field", () => {
    const trip = parseTripQuery({});
    expect(validateSearch({ trip, destinationIata: null, citizenship: null, budget: "0", today: valid.today })).toEqual({
      to: "destinationRequired",
      depart: "dateRequired",
      return: "dateRequired",
      citizenship: "citizenshipRequired",
      budget: "budgetInvalid",
    });
  });

  it.each([
    ["", null],
    ["1 500", 1500],
    ["99,50", 99.5],
  ])("reads budget %j", (input, amount) => {
    expect(parseBudget(input)).toEqual({ ok: true, amount });
  });

  it.each(["0", "-5", "abc", "1e3", "1.234"])("rejects budget %j", (input) => {
    expect(parseBudget(input)).toEqual({ ok: false });
  });
});

describe("city search", () => {
  it("ignores case and diacritics", () => {
    expect(matchesName("baki", ["Bakı"])).toBe(true);
    expect(matchesName("ISTAN", ["İstanbul"])).toBe(true);
    expect(matchesName("gence", ["Gəncə"])).toBe(true);
    expect(matchesName("rom", ["Venesiya", "İtaliya"])).toBe(false);
  });
});

describe("messages", () => {
  const flatten = (value: object, prefix = ""): [string, string][] =>
    Object.entries(value).flatMap(([key, item]) =>
      typeof item === "string" ? [[prefix + key, item]] : flatten(item, `${prefix}${key}.`),
    );
  const base = flatten(az);

  it.each(Object.entries({ az, ru, en, tr }) as [Locale, typeof az][])("%s has every message and valid syntax", (locale, messages) => {
    expect(flatten(messages).map(([key]) => key)).toEqual(base.map(([key]) => key));
    const failures: string[] = [];
    const t = createTranslator({ locale, messages, onError: (error) => failures.push(error.message) }) as unknown as (
      key: string,
      values: object,
    ) => string;
    const values = {
      brand: "x", code: "x", label: "x", value: "x", days: 5, nights: 4, count: 3, city: "x", range: "x", min: 1, max: 2, date: "x",
      left: 32,
      buffer: 60,
      cutoff: 15,
      amount: 307,
    };
    for (const [key] of base) expect(t(key, values)).not.toBe("");
    expect(failures).toEqual([]);
  });
});
