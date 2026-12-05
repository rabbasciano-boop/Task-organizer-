import { readFileSync } from "node:fs";

// These resource files contain plain string and plural values. Check names and
// positional placeholders without rewriting or translating their contents.
const read = (path) => {
  const xml = readFileSync(path, "utf8");
  const entries = new Map();
  const pattern = /<(string|plurals)\s+name="([^"]+)"([^>]*)>([\s\S]*?)<\/\1>/g;
  for (const [, type, name, attributes, value] of xml.matchAll(pattern)) {
    // Android never expects a translation for these (e.g. symbols).
    if (/translatable="false"/.test(attributes)) continue;
    const key = `${type}:${name}`;
    if (entries.has(key)) throw new Error(`Duplicate resource: ${key} in ${path}`);
    entries.set(key, value);
  }
  return entries;
};

const base = read("app/src/main/res/values/strings.xml");
const english = read("app/src/main/res/values-en/strings.xml");
const failures = [];
const placeholders = (value) =>
  [...new Set(value.match(/%\d+\$[a-zA-Z]/g) ?? [])].sort().join(",");
for (const [key, value] of base) {
  if (!english.has(key)) failures.push(`Missing in English: ${key}`);
  else if (placeholders(value) !== placeholders(english.get(key))) {
    failures.push(`Different placeholders: ${key}`);
  }
}
for (const key of english.keys()) if (!base.has(key)) failures.push(`Extra in English: ${key}`);
if (failures.length) {
  console.error(failures.join("\n"));
  process.exitCode = 1;
} else {
  console.log(`Checked ${base.size} resources: keys and positional placeholders match.`);
}
