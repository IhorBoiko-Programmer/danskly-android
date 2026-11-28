// Gives every bundled word a level for learners of Danish as a second language:
//   1 = A1–A2 (beginner), 2 = A2–B1 (intermediate, Prøve i Dansk 3), 3 = B2 and above (advanced).
// Asks the model for a CEFR estimate in batches, then (optionally) adds advanced B2 words per topic
// so level 3 has enough to learn. Writes app/src/main/assets/content/words.json.
// Run by .github/workflows/levels.yml with the OpenCode Go key.
import { readFileSync, writeFileSync } from "node:fs";

const FILE = "app/src/main/assets/content/words.json";
const KEY = (process.env.OPENCODE_KEYS || "").split(/[\s,]+/).filter(Boolean)[0];
const BASE = process.env.AI_BASE_URL || "https://opencode.ai/inference/go/v1";
const MODEL = process.env.AI_MODEL || "deepseek-v4.1-flash";
const ADD_PER_TOPIC = Number(process.env.ADD_PER_TOPIC || 6);
if (!KEY) throw new Error("OPENCODE_KEYS is not set");

async function ask(prompt, session) {
  for (let attempt = 0; attempt < 4; attempt++) {
    try {
      const res = await fetch(`${BASE}/chat/completions`, {
        method: "POST",
        headers: { authorization: `Bearer ${KEY}`, "content-type": "application/json", "x-opencode-session": session },
        body: JSON.stringify({ model: MODEL, messages: [{ role: "user", content: prompt }], max_tokens: 8000, temperature: 0.2 }),
        signal: AbortSignal.timeout(180000),
      });
      if (!res.ok) { console.log(`HTTP ${res.status}`); await new Promise((r) => setTimeout(r, 5000)); continue; }
      const text = (await res.json())?.choices?.[0]?.message?.content || "";
      const m = text.replace(/<think>[\s\S]*?<\/think>/g, "").match(/[\[{][\s\S]*[\]}]/);
      if (m) return JSON.parse(m[0]);
      console.log("no JSON in answer");
    } catch (e) {
      console.log(e.message);
    }
  }
  return null;
}

const data = JSON.parse(readFileSync(FILE, "utf8"));
const label = (w) => (w.article ? `${w.article} ${w.da}` : w.da);
const toLevel = (cefr) => ({ A1: 1, A2: 1, B1: 2, B2: 3, C1: 3, C2: 3 })[String(cefr).toUpperCase().trim()];

// 1. Levels for existing words, in batches of 60.
const todo = data.words.filter((w) => !w.level);
for (let i = 0; i < todo.length; i += 60) {
  const batch = todo.slice(i, i + 60);
  const prompt =
    "Ти — методист з данської як іноземної (Danskuddannelse, Prøve i Dansk). Для кожного слова чи фрази визнач рівень CEFR, " +
    "на якому дорослий іноземець зазвичай його вивчає: A1, A2, B1, B2 або C1. Базові щоденні слова — A1–A2; " +
    "слова для роботи, комуни, лікаря, іспиту PD3 — B1; абстрактні, книжні, суспільно-політичні та рідкісні — B2 або C1.\n" +
    'Поверни ЛИШЕ JSON-об\'єкт {"слово": "A2", ...} з тими самими ключами, що в списку.\n\n' +
    batch.map((w) => `${label(w)} — ${w.uk}`).join("\n");
  const answer = await ask(prompt, `danskly-levels-${i}`);
  let set = 0;
  for (const w of batch) {
    const level = toLevel(answer?.[label(w)] ?? answer?.[w.da]);
    if (level) { w.level = level; set++; }
  }
  console.log(`batch ${i / 60 + 1}: ${set}/${batch.length} labelled`);
}

// 2. Advanced words so level 3 is not empty: a few B2 words per topic.
if (ADD_PER_TOPIC > 0) {
  const known = new Set(data.words.map((w) => w.da.toLowerCase()));
  for (const t of data.topics) {
    const have = data.words.filter((w) => w.topic === t.name && w.level === 3).length;
    if (have >= ADD_PER_TOPIC) continue;
    const prompt =
      `Дай ${ADD_PER_TOPIC} корисних данських слів або сталих виразів рівня B2 на тему «${t.name}» для дорослого, який живе в Данії. ` +
      "Не повторюй ці слова: " + data.words.filter((w) => w.topic === t.name).map(label).join(", ") + ". " +
      'Для іменників вкажи en або et. Поверни ЛИШЕ JSON-масив рядків "данське|переклад українською", наприклад ["en forudsætning|передумова"].';
    const answer = await ask(prompt, `danskly-b2-${t.name}`);
    let added = 0;
    for (const item of Array.isArray(answer) ? answer : []) {
      if (typeof item !== "string" || !item.includes("|")) continue;
      const [d, uk] = item.split("|").map((x) => x.trim());
      const m = d.match(/^(en|et) (.+)$/);
      const da = m ? m[2] : d;
      if (!da || !uk || known.has(da.toLowerCase())) continue;
      known.add(da.toLowerCase());
      data.words.push({ da, uk, topic: t.name, ...(m ? { article: m[1] } : {}), level: 3 });
      added++;
    }
    console.log(`${t.name}: +${added} B2`);
  }
}

// Words the model did not label keep a safe middle level.
for (const w of data.words) if (!w.level) w.level = 2;
writeFileSync(FILE, JSON.stringify(data, null, 1) + "\n");
const count = [1, 2, 3].map((l) => data.words.filter((w) => w.level === l).length);
console.log(`Levels: 1=${count[0]} 2=${count[1]} 3=${count[2]} (total ${data.words.length})`);
