# VENTRO FASHIONS Cloudflare Worker

Worker URL: https://ventro-fashions-api.ventrofashions.workers.dev
D1 database: `ventro-fashions`.

Routes implemented in this source: `GET /health`, `GET /v1/products`, `POST /v1/auth/register`, `POST /v1/auth/login`, and `GET /v1/me`. Public registration creates CUSTOMER only. The Worker requires a `JWT_SECRET` secret binding for auth routes.

For an existing database, apply migrations in order, including `migrations/0003_multicurrency_prices.sql`. It adds server-supplied product price columns for ZAR, BWP, ZMW and GBP. Populate prices directly; do not rely on client-side guessed exchange rates.

Before production: add Cloudflare edge rate limiting/WAF, abuse monitoring, email verification, password reset, token revocation, audit logging, and a controlled out-of-band admin bootstrap. Do not promote roles through public registration. Verify every endpoint against the deployed Worker before using real customer accounts.
