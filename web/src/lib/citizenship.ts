export const CITIZENSHIP_COOKIE = "citizenship";

/** Only citizenships with checked visa rules can be selected. */
export const citizenships = [
  { code: "AZ", supported: true },
  { code: "TR", supported: false },
  { code: "GE", supported: false },
  { code: "RU", supported: false },
] as const;

export type CitizenshipCode = (typeof citizenships)[number]["code"];

export function parseCitizenship(value: string | undefined): CitizenshipCode | null {
  return citizenships.find((item) => item.supported && item.code === value)?.code ?? null;
}
