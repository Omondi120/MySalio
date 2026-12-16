// MySalio anonymous user counter (Cloudflare Worker + D1).
// The app sends, at most once a day per phone: a random ID, the date, the plan (trial/free/paid) and the app version.
// No names, amounts or purchases ever reach this server.
//   POST /ping             <- the app's daily check-in
//   GET  /stats?key=...    <- your dashboard (key = the STATS_KEY secret)

const PLANS = ['trial', 'free', 'paid'];

// Dates are counted on Nairobi time, the same calendar the app uses
const nbDay = (offsetDays = 0) =>
  new Date(Date.now() + offsetDays * 864e5).toLocaleDateString('en-CA', {timeZone: 'Africa/Nairobi'});

export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    const cors = {'Access-Control-Allow-Origin': '*'};

    if (req.method === 'OPTIONS') return new Response(null, {status: 204, headers: {...cors, 'Access-Control-Allow-Methods': 'POST', 'Access-Control-Allow-Headers': 'Content-Type'}});

    if (req.method === 'POST' && url.pathname === '/ping') {
      const text = await req.text();
      if (text.length > 300) return new Response('Too large', {status: 413, headers: cors});
      let d;
      try { d = JSON.parse(text); } catch { return new Response('Bad request', {status: 400, headers: cors}); }
      const id = String(d.id || ''), plan = String(d.plan || ''), v = String(d.v || '').slice(0, 12);
      if (!/^[\w-]{8,64}$/.test(id) || !PLANS.includes(plan)) return new Response('Bad request', {status: 400, headers: cors});
      // Trust the phone's date only within a day of the server's (time zones); otherwise use today
      let day = String(d.day || '');
      if (![nbDay(-1), nbDay(0), nbDay(1)].includes(day)) day = nbDay(0);
      await env.DB.prepare('INSERT OR REPLACE INTO pings (id, day, plan, v) VALUES (?1, ?2, ?3, ?4)').bind(id, day, plan, v).run();
      return new Response(null, {status: 204, headers: cors});
    }

    if (req.method === 'GET' && url.pathname === '/stats') {
      if (!env.STATS_KEY || url.searchParams.get('key') !== env.STATS_KEY) return new Response('Not allowed', {status: 403});
      const today = nbDay(0), d7 = nbDay(-6), d30 = nbDay(-29), d14 = nbDay(-13);
      const one = async (sql, ...b) => (await env.DB.prepare(sql).bind(...b).first('n')) || 0;
      const all = async (sql, ...b) => (await env.DB.prepare(sql).bind(...b).all()).results;

      const dau = await one('SELECT COUNT(DISTINCT id) n FROM pings WHERE day = ?1', today);
      const wau = await one('SELECT COUNT(DISTINCT id) n FROM pings WHERE day >= ?1', d7);
      const mau = await one('SELECT COUNT(DISTINCT id) n FROM pings WHERE day >= ?1', d30);
      const ever = await one('SELECT COUNT(DISTINCT id) n FROM pings');
      // Each active phone's most recent plan, over the last 30 days
      const plans = await all(`SELECT plan, COUNT(*) n FROM (
          SELECT p.id, p.plan FROM pings p
          WHERE p.day = (SELECT MAX(day) FROM pings WHERE id = p.id) AND p.day >= ?1
        ) GROUP BY plan`, d30);
      const daily = await all('SELECT day, COUNT(DISTINCT id) n FROM pings WHERE day >= ?1 GROUP BY day ORDER BY day DESC', d14);
      const fresh = await all('SELECT first AS day, COUNT(*) n FROM (SELECT id, MIN(day) first FROM pings GROUP BY id) WHERE first >= ?1 GROUP BY first', d14);

      const byPlan = Object.fromEntries(PLANS.map(p => [p, (plans.find(r => r.plan === p) || {}).n || 0]));
      const newOn = Object.fromEntries(fresh.map(r => [r.day, r.n]));

      if (url.searchParams.get('format') === 'json') {
        return Response.json({today, dau, wau, mau, ever, byPlan, daily, newUsers: fresh});
      }
      const fmt = n => Number(n).toLocaleString('en-KE');
      const tile = (label, n, sub) => `<div class="t"><span>${label}</span><b>${fmt(n)}</b>${sub ? `<small>${sub}</small>` : ''}</div>`;
      const conv = byPlan.paid + byPlan.free ? Math.round(byPlan.paid / (byPlan.paid + byPlan.free) * 100) : 0;
      const html = `<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>MySalio users</title><meta name="robots" content="noindex">
<style>body{font:15px/1.4 system-ui,sans-serif;margin:0;padding:20px;background:#f4f2ec;color:#14231c;max-width:640px}
h1{font-size:22px;margin:0 0 4px}p.s{margin:0 0 16px;color:#5c6b63}
.g{display:grid;grid-template-columns:repeat(2,1fr);gap:10px;margin-bottom:18px}
.t{background:#fff;border-radius:14px;padding:12px 14px}.t span{display:block;font-size:13px;color:#5c6b63}
.t b{font-size:26px}.t small{display:block;color:#5c6b63;font-size:12px}
table{width:100%;border-collapse:collapse;background:#fff;border-radius:14px;overflow:hidden}
td,th{padding:8px 12px;text-align:left;border-top:1px solid #eee}th{background:#fafaf7;font-size:13px;color:#5c6b63}
td:not(:first-child),th:not(:first-child){text-align:right}</style></head><body>
<h1>MySalio users</h1><p class="s">Anonymous count · ${today} (Nairobi) · one phone = one user</p>
<div class="g">
${tile('Active today', dau)}${tile('Active last 7 days', wau)}
${tile('Active last 30 days', mau)}${tile('All phones ever', ever)}
${tile('On free trial', byPlan.trial, 'last 30 days')}${tile('Paying', byPlan.paid, `${conv}% of those past their trial`)}
${tile('Free (trial ended)', byPlan.free, 'last 30 days')}
</div>
<table><tr><th>Day</th><th>Active</th><th>New</th></tr>
${daily.map(r => `<tr><td>${r.day}</td><td>${fmt(r.n)}</td><td>${fmt(newOn[r.day] || 0)}</td></tr>`).join('') || '<tr><td colspan="3">No check-ins yet</td></tr>'}
</table></body></html>`;
      return new Response(html, {headers: {'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store'}});
    }

    return new Response('MySalio counter', {status: 404, headers: cors});
  }
};
