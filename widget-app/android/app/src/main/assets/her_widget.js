const PAIR_CODE = "__PAIR_CODE__";
const U = "https://raw.githubusercontent.com" +
  "/Chriskal-a11y/Recipe-Book" +
  "/claude/project-thread-e0ghfc" +
  "/widget-app/iphone/main.js";
const fm = FileManager.local();
const dir = fm.documentsDirectory();
const p = fm.joinPath(dir, "chris_main.js");
try {
  const c = await new Request(U).loadString();
  if (c.indexOf("CHRIS_WIDGET") >= 0) fm.writeString(p, c);
} catch (e) {}
if (!fm.fileExists(p)) throw new Error("No internet yet");
const code = fm.readString(p);
const src = "(async function (PAIR_CODE) {\n" +
  code + "\n})";
const run = eval(src);
await run(PAIR_CODE);
