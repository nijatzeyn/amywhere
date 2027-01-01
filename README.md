# Amywhere

Trip planner: fare, visa and costs for a city and dates.

| Folder | Contents |
| --- | --- |
| `web` | Next.js frontend |
| `backend` | Spring Boot API, see its README |

## Web

Needs Node 22+.

```sh
cd web
npm install
npm run dev        # http://localhost:3000, sample data (.env.development)
npm run lint
npm run typecheck
npm test           # unit tests
npm run build && npm run e2e   # browser and accessibility tests
```

### Run in production

Needs a Node server; it cannot be exported as static files.

```sh
cd web
npm ci
npm run build
SITE_URL=https://example.com COMING_SOON=1 npm start
```

Settings are read at run time, so changing them needs a restart, not a build:

| Variable | Purpose |
| --- | --- |
| `SITE_URL` | Public address for canonical and share links |
| `COMING_SOON` | `1` shows only the "coming soon" page, without the API |
| `API_BASE_URL` | Backend address, needed once `COMING_SOON` is off |
| `API_MOCK` | `1` serves sample data instead of the API |

Rules worth knowing:

- The budget never goes into a URL, cookie or log. It stays in the browser tab.
- Dates are `YYYY-MM-DD` strings and "today" is the Baku calendar day.
- Name and slogan: `web/src/lib/brand.ts`. Colours: `web/src/app/globals.css`. Texts: `web/src/messages`.
- `web/src/lib/api/types.ts` follows the API contract draft until types are generated from OpenAPI.
