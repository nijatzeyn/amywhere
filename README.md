# Amywhere

Trip planner: fare, visa and costs for a city and dates.

| Folder | Contents |
| --- | --- |
| `web` | Next.js frontend |
| `backend` | API (to be added) |

## Web

Needs Node 22+.

```sh
cd web
npm install
npm run dev        # http://localhost:3000, sample data (.env.development)
npm run typecheck
npm test           # unit tests
npm run build && npm run e2e   # browser and accessibility tests
```

`next start` needs `API_BASE_URL`, or `API_MOCK=1` for sample data. See `web/.env.example`.

Rules worth knowing:

- The budget never goes into a URL, cookie or log. It stays in the browser tab.
- Dates are `YYYY-MM-DD` strings and "today" is the Baku calendar day.
- Name and slogan: `web/src/lib/brand.ts`. Colours: `web/src/app/globals.css`. Texts: `web/src/messages`.
- `web/src/lib/api/types.ts` follows the API contract draft until types are generated from OpenAPI.
