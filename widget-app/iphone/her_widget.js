// "Chris" widget for Scriptable (iPhone).
// Shows Chris's local time, whether he is Free / Not available / Sleeping,
// and the days left on the contract. Each refresh also sends this phone's
// time zone to Chris's widget, so keep the phone's time zone set to ship time.

const SUPABASE_URL = "https://dzdqplblyxpdzmtnwqab.supabase.co";
const SUPABASE_KEY = "sb_publishable_OW-fL59WYIxEnSa-rIfSuA_wtqo-H55";
const PAIR_CODE = "__PAIR_CODE__";
const DEFAULT_CONTRACT_END = "2027-04-05";

const RED = "#C62828", BLUE = "#1565C0", GREEN = "#2E7D32", GREY = "#546E7A";

async function rpc(fn, body) {
  const r = new Request(SUPABASE_URL + "/rest/v1/rpc/" + fn);
  r.method = "POST";
  r.headers = { apikey: SUPABASE_KEY, "Content-Type": "application/json" };
  r.body = JSON.stringify(body);
  const text = await r.loadString();
  if (r.response && r.response.statusCode >= 400) throw new Error(text);
  return text ? JSON.parse(text) : null;
}

const fm = FileManager.local();
const cachePath = fm.joinPath(fm.documentsDirectory(), "chris-widget-cache.json");
const now = new Date();
const myTz = Intl.DateTimeFormat().resolvedOptions().timeZone;

let chris = null, offline = false;
try {
  await rpc("widget_put", { p_code: PAIR_CODE, p_who: "her", p_data: {
    tz: myTz, offset_min: -now.getTimezoneOffset(), updated_ms: now.getTime() } });
  const all = await rpc("widget_get", { p_code: PAIR_CODE });
  chris = all && all.chris;
  if (chris) fm.writeString(cachePath, JSON.stringify(chris));
} catch (e) {
  offline = true;
  if (fm.fileExists(cachePath)) chris = JSON.parse(fm.readString(cachePath));
}

// ---- Work out Chris's status from his busy / sleep blocks ----
const t = now.getTime();
const blocks = ((chris && chris.blocks) || []).slice().sort((a, b) => a.s - b.s);
const covering = k => blocks.filter(b => b.k === k && b.s <= t && b.e > t);
let status, label, target = null;
if (!chris) {
  status = "Waiting for Chris"; label = "";
} else if (covering("busy").length) {
  status = "Not available"; label = "Free again in";
  let end = Math.max(...covering("busy").map(b => b.e)), grew = true;
  while (grew) { grew = false; for (const b of blocks) if (b.k === "busy" && b.s <= end && b.e > end) { end = b.e; grew = true; } }
  target = end;
} else if (covering("sleep").length) {
  status = "Sleeping"; label = "Wakes up in";
  target = Math.max(...covering("sleep").map(b => b.e));
} else {
  status = "Free"; label = "Free for";
  const next = blocks.filter(b => b.s > t)[0];
  target = next ? next.s : null;
  if (!target) label = "";
}
const stale = chris && (t - chris.updated_ms > 48 * 3600 * 1000);
const color = !chris || stale ? GREY : status === "Not available" ? RED : status === "Sleeping" ? BLUE : GREEN;
if (stale) { status = "No recent update"; label = ""; target = null; }

// ---- Days until contract end (your local date) ----
const endStr = (chris && chris.contract_end) || DEFAULT_CONTRACT_END;
const [y, m, d] = endStr.split("-").map(Number);
const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
const days = Math.round((new Date(y, m - 1, d) - today) / 86400000);

// ---- Chris's clock: a timer that started at his midnight shows his current time ----
const chrisTz = (chris && chris.tz) || "Europe/Paris";
const parts = {};
new Intl.DateTimeFormat("en-GB", { timeZone: chrisTz, hour: "2-digit", minute: "2-digit", second: "2-digit", hourCycle: "h23" })
  .formatToParts(now).forEach(p => parts[p.type] = p.value);
const h = Number(parts.hour), mi = Number(parts.minute), se = Number(parts.second);
const sinceMidnight = (h * 3600 + mi * 60 + se) * 1000;

// ---- Draw ----
const w = new ListWidget();
w.backgroundColor = new Color(color);
w.setPadding(14, 16, 14, 16);
const row = w.addStack();
row.layoutHorizontally();

const left = row.addStack(); left.layoutVertically();
const city = chrisTz.split("/").pop().replace(/_/g, " ");
const l1 = left.addText("Chris · " + city); l1.font = Font.systemFont(12); l1.textColor = new Color("#FFFFFF", 0.85);
if (h >= 1) {
  const clock = left.addDate(new Date(t - sinceMidnight));
  clock.applyTimerStyle();
  clock.font = Font.boldMonospacedSystemFont(30); clock.textColor = Color.white(); clock.minimumScaleFactor = 0.6;
} else {
  const clock = left.addText(parts.hour + ":" + parts.minute);
  clock.font = Font.boldMonospacedSystemFont(30); clock.textColor = Color.white();
}
const st = left.addText(status); st.font = Font.boldSystemFont(18); st.textColor = Color.white(); st.minimumScaleFactor = 0.7;

row.addSpacer();
const right = row.addStack(); right.layoutVertically();
if (label && target) {
  const cl = right.addText(label); cl.font = Font.systemFont(12); cl.textColor = new Color("#FFFFFF", 0.85); cl.rightAlignText();
  const cd = right.addDate(new Date(target)); cd.applyTimerStyle();
  cd.font = Font.boldMonospacedSystemFont(22); cd.textColor = Color.white(); cd.rightAlignText();
}
right.addSpacer(6);
const dt = right.addText(days > 0 ? days + " days to go" : days === 0 ? "Last day!" : "Contract ended");
dt.font = Font.systemFont(14); dt.textColor = Color.white(); dt.rightAlignText();
if (chris) {
  const df = new DateFormatter(); df.dateFormat = "EEE HH:mm";
  const up = right.addText((offline ? "offline · " : "") + "his phone " + df.string(new Date(chris.updated_ms)));
  up.font = Font.systemFont(10); up.textColor = new Color("#FFFFFF", 0.7); up.rightAlignText();
}

// Ask iOS to refresh soon, and right when the status changes.
let refresh = t + 10 * 60 * 1000;
if (target && target < refresh) refresh = target + 5000;
w.refreshAfterDate = new Date(refresh);

if (config.runsInWidget) Script.setWidget(w); else await w.presentMedium();
Script.complete();
