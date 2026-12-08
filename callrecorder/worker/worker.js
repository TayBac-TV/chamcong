// Cloudflare Worker: nhận file ghi âm từ trang upload.html và đẩy lên Lark Drive.
// App Secret của Lark chỉ nằm ở đây (Secrets), không lộ ra trang web.
let cached = { token: null, exp: 0 };

async function tenantToken(env) {
  if (cached.token && Date.now() < cached.exp) return cached.token;
  const r = await fetch(`${env.LARK_DOMAIN}/open-apis/auth/v3/tenant_access_token/internal`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ app_id: env.LARK_APP_ID, app_secret: env.LARK_APP_SECRET }),
  });
  const j = await r.json();
  if (j.code !== 0) throw new Error("Lark token: " + j.msg);
  cached = { token: j.tenant_access_token, exp: Date.now() + (j.expire - 300) * 1000 };
  return cached.token;
}

export default {
  async fetch(req, env) {
    const cors = {
      "Access-Control-Allow-Origin": env.ALLOWED_ORIGIN || "*",
      "Access-Control-Allow-Headers": "Content-Type",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
    };
    const out = (obj, status = 200) =>
      new Response(JSON.stringify(obj), { status, headers: { ...cors, "Content-Type": "application/json" } });
    if (req.method === "OPTIONS") return new Response(null, { headers: cors });
    if (req.method !== "POST") return out({ ok: false, error: "POST only" }, 405);

    try {
      const form = await req.formData();
      if (form.get("code") !== env.ACCESS_CODE) return out({ ok: false, error: "Sai mã truy cập" }, 401);
      const file = form.get("file");
      if (!file || typeof file === "string") return out({ ok: false, error: "Thiếu file" }, 400);
      if (file.size > 20 * 1024 * 1024) return out({ ok: false, error: "File quá 20MB" }, 413);

      const sale = String(form.get("sale") || "sale").replace(/[^\p{L}\p{N}_-]/gu, "_");
      const d = new Date(Number(form.get("modified")) || Date.now());
      const p = (n) => String(n).padStart(2, "0");
      const stamp = `${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}_${p(d.getHours())}${p(d.getMinutes())}${p(d.getSeconds())}`;
      const name = `${sale}_${stamp}_${file.name}`;

      const f = new FormData();
      f.append("file_name", name);
      f.append("parent_type", "explorer");
      f.append("parent_node", env.FOLDER_TOKEN);
      f.append("size", String(file.size));
      f.append("file", file, name);
      const r = await fetch(`${env.LARK_DOMAIN}/open-apis/drive/v1/files/upload_all`, {
        method: "POST",
        headers: { Authorization: `Bearer ${await tenantToken(env)}` },
        body: f,
      });
      const j = await r.json();
      if (j.code !== 0) { cached.token = null; return out({ ok: false, error: `Lark ${j.code}: ${j.msg}` }, 502); }
      return out({ ok: true, name });
    } catch (e) {
      return out({ ok: false, error: String(e.message || e) }, 500);
    }
  },
};
