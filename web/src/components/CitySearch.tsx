"use client";

import { useEffect, useRef, useState } from "react";
import { useRouter } from "@/i18n/navigation";
import { toQuery, type TripQuery } from "@/lib/search";
import ui from "./ui.module.css";

type Props = { trip: TripQuery; pathname: "/from" | "/to"; initial: string; label: string };

/** Results are filtered on the server through `q`; without JavaScript this is a plain GET form. */
export function CitySearch({ trip, pathname, initial, label }: Props) {
  const router = useRouter();
  const [value, setValue] = useState(initial);
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined);
  const query = toQuery(trip);

  useEffect(() => () => clearTimeout(timer.current), []);

  function change(next: string) {
    setValue(next);
    clearTimeout(timer.current);
    timer.current = setTimeout(() => {
      const q = next.trim();
      router.replace({ pathname, query: q ? { ...query, q } : query }, { scroll: false });
    }, 200);
  }

  return (
    <form role="search" className={ui.stack} onSubmit={(event) => event.preventDefault()}>
      {Object.entries(query).map(([name, hidden]) => (
        <input key={name} type="hidden" name={name} value={hidden} />
      ))}
      <label htmlFor="city" className={ui.label}>
        {label}
      </label>
      <input
        id="city"
        name="q"
        className={ui.input}
        autoComplete="off"
        maxLength={60}
        value={value}
        onChange={(event) => change(event.target.value)}
      />
    </form>
  );
}
