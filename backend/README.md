# Amywhere API

Java 21, Spring Boot, PostgreSQL. You need JDK 21 and Docker.

```bash
cd backend
docker compose up -d      # local PostgreSQL
./mvnw spring-boot:run    # http://localhost:8080
./mvnw verify             # all tests; they start their own throwaway PostgreSQL
```

- API page: http://localhost:8080/swagger-ui.html
- OpenAPI file: http://localhost:8080/v3/api-docs
- Example: http://localhost:8080/v1/destinations?locale=az

## How the code is organised

Packages follow features, not layers. `destination` is the example to copy:

| File | Role |
| --- | --- |
| `DestinationController` | HTTP only: URL and parameters |
| `DestinationService` | Business logic and transactions |
| `DestinationTranslationRepository` | Database queries |
| `Destination`, `DestinationTranslation` | Tables as Java classes (entities) |
| `DestinationResponse` | JSON sent to the client; entities never leave the service |

Shared code is in `common`. Every error has the `ApiError` shape with a code from `ErrorCode`.

The database schema changes only through a new file in `src/main/resources/db/migration`
(`V3__...sql`). Never edit a migration that has already been merged.

Secrets are never committed. Database settings come from `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`.

## Content files

Places come from three CSV files in `src/main/resources/content/`. They replace the database content
at every startup. If a file has a mistake, the application lists all problems and does not start.

Put only approved texts there. This repository may be public, so no drafts and no internal notes.

| File | Columns |
| --- | --- |
| `places.csv` | `place_id, destination_id, kind, map_query, check_before_visit, source_url, checked_at, status` |
| `place_translations.csv` | `place_id, locale, name, description, note` |
| `place_prices.csv` | `place_id, valid_from, valid_to, min, max, currency, source_url, checked_at, status` |

- `kind`: `famous` or `hiddenGem`. `status`: `confirmed`, `unconfirmed` or `conflicting`.
- Every place needs all four languages. `note` may be empty.
- Dates are `YYYY-MM-DD`; an empty `valid_from` or `valid_to` means no limit, and both days count.
- `0,0` means free. Empty `min`, `max` and `currency` mean the price is unknown.
- Price periods of one place must not overlap and must use one currency.

Visa rules come from two more files in the same directory. They are kept in memory, not in the database.

| File | Columns |
| --- | --- |
| `visa_rules.csv` | `citizenship, country_code, requirement, apply_country_code, processing_min_days, processing_max_days, fee_amount, fee_currency, service_fee_amount, service_fee_currency, allowed_stay_days, official_url, cutoff_days, buffer_days, opens_months_before, open_fields, source_url, checked_at, status` |
| `visa_texts.csv` | `citizenship, country_code, locale, type, apply_at, passport_validity, notes` |

- `requirement`: `none`, `eVisa` or `visa`.
- `apply_country_code`: the country whose mission decides, e.g. `FR` for Belgium.
- `open_fields`: fields less certain than the rule, e.g. `serviceFee:unconfirmed;processingDays:missing`.
- The `az` text is required. Other languages fall back to it. Separate notes with `|`.

Events, risks and local fees are kept in memory too. Each has a file with facts and a file with texts.

| File | Columns |
| --- | --- |
| `events.csv` | `event_id, destination_id, starts_on, ends_on, source_url, checked_at, status` |
| `event_translations.csv` | `event_id, locale, name, description, note` |
| `risks.csv` | `risk_id, destination_id, kind, months, starts_on, ends_on, source_url, checked_at, status` |
| `risk_translations.csv` | `risk_id, locale, impact, advice` |
| `local_fees.csv` | `fee_id, destination_id, obligation, unit, rate, currency, max_nights, free_below, valid_from, valid_to, source_url, checked_at, status` |
| `local_fee_translations.csv` | `fee_id, locale, name, reason, applies_to` |

- Every id needs all four languages. `description` and `note` may be empty. Ids look like `vce-carnival-2027`.
- Events: one row per year. Leave both dates empty until they are announced; such a row is not shown.
  Only `confirmed` dates are shown as exact. Do not add cancelled events.
- Risks: `kind` is `flood`, `heavyRain`, `crowds`, `closure` or `other`. Fill either `months` (`7;8`, every
  year) or the dates (one period), not both. Leave `ends_on` empty if the end is not announced.
- Fees: `obligation` is `mandatory` or `optional`. Only mandatory fees are part of the trip total. `unit`:
  `personNight`, `roomNight`, `lodgingPercent` or `oneOff` (once per person). A new rate is a new row with
  the same `fee_id` and other dates. Leave `rate` empty if the fee exists but its amount is unknown. Write
  `0` only if it is confirmed that there is no fee. Nights cheaper than `free_below` are free. Do not add
  taxes that are part of the ticket.

See `src/test/resources/content-fixture` for an example.

Prices are converted to AZN with the official rates of the Central Bank (`CbarClient`), fetched at
startup and every 6 hours. If the bank cannot be reached, the last rates are used for up to 7 days.
The bank does not publish EGP, so paid places in Cairo show only the local price for now.

Trip costs come from two more files, also kept in memory. A city without rows gets no total.

| File | Columns |
| --- | --- |
| `daily_costs.csv` | `destination_id, kind, level, amount, currency, source_url, checked_at, status` |
| `insurance_prices.csv` | `country_code, max_days, amount, currency, source_url, checked_at, status` |

- One row per source. `kind`: `lodging` (per night), `food` or `transport` (per day). `level`: `low` or `high`.
- If a source gives a range, write its midpoint. The application averages the sources.
- `max_days`: the longest trip the policy covers. Each seller is its own row.

## Fares

`GET /v1/destinations/{id}/flight-price` asks Travelpayouts for the exact dates, and suggests up to
three other dates with the same trip length. Every shown fare was confirmed for its exact dates.

| Variable | Meaning |
| --- | --- |
| `TRAVELPAYOUTS_TOKEN` | API token. Secret: never commit it. Without it fares are `SOURCE_UNAVAILABLE` |
| `TRAVELPAYOUTS_MARKER` | Partner id added to ticket links. Not secret |
| `FARE_REFRESH_ENABLED` | `true` loads 12 months for the main origins every 3 hours. Off by default, because one cycle is about 1350 requests |

`GET /v1/trip-ideas` uses only fares that the background job has stored, so it is empty until the job
has run. Start the application with `FARE_REFRESH_ENABLED=true` to fill it.

## Origins

`GET /v1/origins` searches the city list of the fare source. The application loads the list at startup
and then once a week. Until the first load only the main origins are known. The list is not in this
repository, because its licence is not clear.

## Budget

`POST /v1/budget-estimates` adds up the trip for one adult and compares it with the budget. If the
budget is not clearly enough, it also looks for savings and other destinations. The budget is sent in
the body and is never stored or logged. The limits are in `application.yml` under `amywhere.budget`.

`POST /v1/surprise` finds cities for a budget, dates and a citizenship. `GET /v1/anywhere` returns every
city for the same dates. Both ask the fare source for all cities at once, and each answer is reused for
15 minutes.

## Running it on a server

The `Dockerfile` builds and starts the application. The server must be able to reach PostgreSQL 16,
`api.travelpayouts.com` and `www.cbar.az`. Flyway creates the tables at the first start. The health
check is `/actuator/health`. Set these variables, and the fare variables above:

| Variable | Meaning |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | For example `jdbc:postgresql://host:5432/name`. The password is secret |
| `PORT` | Port to listen on, 8080 by default. Most hosts set it themselves |
| `WEB_ORIGINS` | Addresses of the web application, separated by commas. Without it browsers on other addresses are refused |
| `CLIENT_IP_HEADER` | Header in which the host's proxy sends the client address, for example `X-Real-IP`. Without it all visitors behind the proxy share one request limit. Do not set it if clients can send the header themselves |
| `WEB_SERVER_KEY` | Secret shared with our web server, at least 32 random characters. Never commit it |

Browsers talk to our web server and not to this API. The web server sends the key in `X-Server-Key` and
the visitor's address in `X-Client-IP`, so that the limit counts visitors. With the key but without an
address there is no limit. Without the key `X-Client-IP` is ignored.

One client may send 120 requests a minute (`amywhere.web.requests-per-minute`); then the answer is 429
with `Retry-After`. The count is kept in memory, so every running copy counts for itself.
