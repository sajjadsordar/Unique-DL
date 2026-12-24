# Facebook Profile Info Viewer — FastAPI Backend

Standalone Python backend module for the **Unique DL** Android app's **FB Profile Info Viewer** screen.

## Structure
- `fb_extractor.py` — `FacebookPublicExtractor` (public-only extraction, URL normalization, tracking parameter stripping, `>10` / `≤10` photo grid logic, restricted-field tagging).
- `app.py` — FastAPI server with:
  - `GET /api/fb/health`
  - `POST /api/fb/profile` (`{"url": "..."}`, optional `X-FB-Cookie` header)
  - `POST /api/fb/batch` (`{"urls": ["..."]}`, max 20 URLs)
- `requirements.txt` — Python dependencies.
- `.env.example` — Environment variable placeholders (never commit real cookies).

## Environment Variables
- `FB_COOKIE` *(optional)* — Server-side fallback cookie if you run your own private instance. Never hardcode it in source control.
- `ALLOWED_ORIGINS` *(optional)* — Comma-separated CORS origins for browser clients.
- `REDIS_URL` *(optional)* — Redis connection string for shared 30-minute caching. If omitted, an in-memory TTL cache is used.

## Local Run
```bash
cd backend/fb_profile_viewer
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
uvicorn app:app --host 0.0.0.0 --port 8000
```

Deploy behind **HTTPS** (e.g., Reverse Proxy / Nginx / Cloud Run / Render / Railway) because the Android app enforces HTTPS-only backend URLs.

## Sample Requests
```bash
curl -s https://your-api.example.com/api/fb/health

curl -s -X POST https://your-api.example.com/api/fb/profile \
  -H "Content-Type: application/json" \
  -d '{"url": "https://www.facebook.com/zuck"}'

curl -s -X POST https://your-api.example.com/api/fb/batch \
  -H "Content-Type: application/json" \
  -d '{"urls": ["https://www.facebook.com/zuck", "https://www.facebook.com/meta"]}'
```

## Privacy & Limitations
- Only publicly visible profile data (or data visible to a user-supplied session cookie) is returned.
- Friends-only, "Only Me", or locked profile sections cannot be bypassed and are reported inside `restricted_fields`.
- Never log `X-FB-Cookie` headers in your reverse proxy or hosting dashboard.

## Verification Checklist
- [ ] Public profile returns `account_type: "public"`, avatar/cover URLs, and populated About fields.
- [ ] Restricted/locked profile returns `account_type: "restricted"` with non-empty `restricted_fields`.
- [ ] Invalid / non-Facebook URL returns HTTP `400`.
- [ ] Exceeding `10 req/min` per IP returns HTTP `429`.
- [ ] Batch request processes up to `20` URLs and isolates per-item errors.
