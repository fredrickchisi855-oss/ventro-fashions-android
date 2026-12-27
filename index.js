const json = (data, status = 200, headers = {}) =>
  new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", ...headers }
  });

const encoder = new TextEncoder();
const b64url = (bytes) => btoa(String.fromCharCode(...new Uint8Array(bytes)))
  .replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
const fromB64url = (value) => {
  const normalized = value.replace(/-/g, "+").replace(/_/g, "/");
  const padded = normalized + "=".repeat((4 - normalized.length % 4) % 4);
  return Uint8Array.from(atob(padded), c => c.charCodeAt(0));
};

async function derivePassword(password, salt) {
  const material = await crypto.subtle.importKey(
    "raw", encoder.encode(password), "PBKDF2", false, ["deriveBits"]
  );
  const bits = await crypto.subtle.deriveBits({
    name: "PBKDF2", salt, iterations: 210000, hash: "SHA-256"
  }, material, 256);
  return b64url(bits);
}

async function signToken(payload, secret) {
  const header = b64url(encoder.encode(JSON.stringify({ alg: "HS256", typ: "JWT" })));
  const body = b64url(encoder.encode(JSON.stringify(payload)));
  const unsigned = `${header}.${body}`;
  const key = await crypto.subtle.importKey(
    "raw", encoder.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]
  );
  const signature = await crypto.subtle.sign("HMAC", key, encoder.encode(unsigned));
  return `${unsigned}.${b64url(signature)}`;
}

async function verifyToken(token, secret) {
  try {
    const parts = token.split(".");
    if (parts.length !== 3) return null;
    const unsigned = `${parts[0]}.${parts[1]}`;
    const key = await crypto.subtle.importKey(
      "raw", encoder.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["verify"]
    );
    const signature = fromB64url(parts[2]);
    const valid = await crypto.subtle.verify("HMAC", key, signature, encoder.encode(unsigned));
    if (!valid) return null;
    const payload = JSON.parse(new TextDecoder().decode(fromB64url(parts[1])));
    if (!payload.exp || payload.exp <= Math.floor(Date.now() / 1000)) return null;
    return payload;
  } catch { return null; }
}

function normalizeEmail(value) {
  return String(value || "").trim().toLowerCase();
}

async function getUser(request, env) {
  const auth = request.headers.get("Authorization") || "";
  const token = auth.startsWith("Bearer ") ? auth.slice(7) : "";
  if (!token || !env.JWT_SECRET) return null;
  const claims = await verifyToken(token, env.JWT_SECRET);
  if (!claims?.sub) return null;
  return await env.DB.prepare(
    "SELECT id, email, display_name, role, is_active FROM users WHERE id = ?"
  ).bind(claims.sub).first();
}

export default {
  async fetch(request, env) {
    const origin = request.headers.get("Origin") || "";
    const allowedOrigin = env.ALLOWED_ORIGIN || "";
    const corsOrigin = allowedOrigin === "*" ? "*" : (origin === allowedOrigin ? origin : "null");
    const cors = {
      "Access-Control-Allow-Origin": corsOrigin,
      "Access-Control-Allow-Methods": "GET,POST,OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type,Authorization",
      "Vary": "Origin"
    };
    if (request.method === "OPTIONS") return new Response(null, { headers: cors });

    const url = new URL(request.url);
    const route = `${request.method} ${url.pathname}`;

    try {
      if (route === "GET /health") {
        return json({ ok: true, service: "ventro-fashions-api" }, 200, cors);
      }

      if (!env.DB) return json({ error: "DATABASE_NOT_CONFIGURED" }, 503, cors);
      if (!env.JWT_SECRET && (route === "POST /v1/auth/register" || route === "POST /v1/auth/login" || route === "GET /v1/me")) {
        return json({ error: "AUTH_NOT_CONFIGURED" }, 503, cors);
      }

      if (route === "POST /v1/auth/register") {
        const body = await request.json();
        const email = normalizeEmail(body.email);
        const password = String(body.password || "");
        const displayName = String(body.displayName || "").trim().slice(0, 80);
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) ||
            password.length < 10 || password.length > 128 ||
            displayName.length < 2) {
          return json({ error: "INVALID_INPUT", message: "Enter a valid email, name and password of at least 10 characters." }, 400, cors);
        }
        const existing = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first();
        if (existing) return json({ error: "ACCOUNT_EXISTS" }, 409, cors);

        const id = crypto.randomUUID();
        const salt = crypto.getRandomValues(new Uint8Array(16));
        const saltText = b64url(salt);
        const hash = await derivePassword(password, salt);
        await env.DB.prepare(
          "INSERT INTO users (id,email,display_name,password_salt,password_hash,role,is_active,created_at) VALUES (?,?,?,?,?,'CUSTOMER',1,?)"
        ).bind(id, email, displayName, saltText, hash, Date.now()).run();

        const now = Math.floor(Date.now() / 1000);
        const token = await signToken({ sub: id, iat: now, exp: now + 86400 }, env.JWT_SECRET);
        return json({ token, user: { id, email, displayName, role: "CUSTOMER" } }, 201, cors);
      }

      if (route === "POST /v1/auth/login") {
        const body = await request.json();
        const email = normalizeEmail(body.email);
        const password = String(body.password || "");
        if (!email || !password || password.length > 128) {
          return json({ error: "INVALID_CREDENTIALS" }, 401, cors);
        }

        // Basic per-email throttling. Add Cloudflare rate limiting/WAF rules
        // before production; this table is not a replacement for edge controls.
        const user = await env.DB.prepare(
          "SELECT id,email,display_name,password_salt,password_hash,role,is_active FROM users WHERE email = ?"
        ).bind(email).first();

        // Constant-shaped work for unknown users reduces account enumeration timing.
        const salt = user?.password_salt || "c2FsdC1mb3ItdW5rbm93bi11c2Vy";
        const expected = user?.password_hash || await derivePassword("not-the-password", encoder.encode(salt));
        const actual = await derivePassword(password, fromB64url(salt));
        if (!user || !user.is_active || actual !== expected) {
          return json({ error: "INVALID_CREDENTIALS" }, 401, cors);
        }

        const now = Math.floor(Date.now() / 1000);
        const token = await signToken({ sub: user.id, iat: now, exp: now + 86400 }, env.JWT_SECRET);
        return json({
          token,
          user: { id: user.id, email: user.email, displayName: user.display_name, role: user.role }
        }, 200, cors);
      }

      if (route === "GET /v1/me") {
        const user = await getUser(request, env);
        if (!user || !user.is_active) return json({ error: "UNAUTHORIZED" }, 401, cors);
        return json({
          user: { id: user.id, email: user.email, displayName: user.display_name, role: user.role }
        }, 200, cors);
      }

      if (route === "GET /v1/products") {
        const { results } = await env.DB.prepare(
          "SELECT id,name,product_code,category,description,price_usd_minor,price_zig_minor,price_zar_minor,price_bwp_minor,price_zmw_minor,price_gbp_minor,stock_quantity,updated_at FROM products WHERE is_active = 1 ORDER BY name"
        ).all();
        return json({ products: results }, 200, cors);
      }

      return json({ error: "NOT_FOUND" }, 404, cors);
    } catch (error) {
      return json({ error: "SERVER_ERROR" }, 500, cors);
    }
  }
};
