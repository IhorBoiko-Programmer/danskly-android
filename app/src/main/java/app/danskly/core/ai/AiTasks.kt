package app.danskly.core.ai

import app.danskly.core.json.JsonValue
import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.json.str
import app.danskly.core.json.strOrNull
import app.danskly.core.json.strings
import app.danskly.core.model.Article
import app.danskly.core.model.Example
import app.danskly.core.model.GrammarRule
import app.danskly.core.model.Word
import app.danskly.core.model.WordDetails
import app.danskly.core.model.WritingTask
import app.danskly.core.progress.ProgressCodec
import app.danskly.core.text.TextTools

/** The prompts the app sends to the AI, and the parsing of the structured answers. */
object AiTasks {
    /** How many tasks the AI adds when practising one rule. */
    const val RULE_TASKS = 5


    const val TEACHER =
        "Ти — доброзичливий викладач данської для україномовного студента рівня A2–B1, який готується до модульного тесту " +
            "Danskuddannelse 3, модуль 5. Відповідай українською, данські приклади давай данською. " +
            "Не використовуй markdown (без зірочок, решіток і таблиць), лише простий текст. " +
            "Пиши коротко й по суті: без вступів на кшталт «Звичайно!» чи «Чудове питання», без повторення питання, " +
            "без зайвих похвал і без підсумків наприкінці."

    private const val JSON_ONLY = "\n\nВідповідай лише чистим JSON, без пояснень і без ```."

    /** Ready-made conversation starters for the AI tutor. */
    val chatStarters = listOf(
        "Розмова: подорожі" to "Давай розмовляти данською про подорожі. Став мені питання по одному й виправляй мої помилки.",
        "Вправа на переклад" to "Дай 5 речень українською для перекладу данською на тему роботи, потім перевір мої відповіді.",
        "Пояснити правило" to "Поясни простою мовою, де в данській ставити ikke: до дієслова чи після.",
        "Усний іспит" to "Проведи зі мною коротке інтерв’ю данською, як на усній частині тесту, і дай відгук.",
    )

    /**
     * Checks one spoken answer to a conversation question: a better version, the mistakes and a phrase to learn.
     * The answer comes from speech recognition, so punctuation and obvious mishearings are not counted.
     */
    fun answerCheck(question: String, answer: String): List<ChatMessage> = listOf(
        ChatMessage(
            Role.USER,
            "$TEACHER\nСтудент усно відповів на питання з розмовної теми. Перевір відповідь. Пиши простим текстом із трьома пунктами:\n" +
                "1) Краще так: уся відповідь правильною природною данською, близько до слів студента, рівень B1.\n" +
                "2) Помилки: до 4 у форматі «фрагмент → виправлення — коротке пояснення українською». Якщо помилок немає, так і напиши.\n" +
                "3) Додай у відповідь: 1–2 вирази данською з перекладом, щоб відповідь була багатшою (аргумент, приклад, інша думка).\n" +
                "Текст розпізнано з мовлення телефоном: не зважай на пунктуацію й очевидні помилки розпізнавання.\n\n" +
                "Питання: $question\nВідповідь студента: ${answer.trim()}",
        ),
    )

    /** Prefixes the teacher instructions to the first user message of a chat. */
    fun chat(history: List<ChatMessage>): List<ChatMessage> = history.mapIndexed { i, m ->
        if (i == 0 && m.role == Role.USER) m.copy(content = "$TEACHER\n\n${m.content}") else m
    }

    fun wordDetailsPrompt(word: Word): String {
        val examples = if (word.isVerb) {
            "examples — 4 короткі речення, по одному на кожну форму з forms, label = назва форми."
        } else {
            "examples — 6 коротких речень у різних ситуаціях, label = 1–3 слова про ситуацію."
        }
        return "$TEACHER\nТи укладаєш словникову статтю для слова «${word.display}» (переклад: ${word.ukrainian}). Поверни ЛИШЕ JSON такої форми:\n" +
            "{\"pos\":\"частина мови українською\",\"forms\":[[\"назва форми українською\",\"данська форма\"]],\"usage\":\"2–3 речення українською: коли й у яких ситуаціях вживається слово, з чим його не плутати\",\"examples\":[{\"label\":\"...\",\"da\":\"...\",\"uk\":\"...\"}],\"phrases\":[{\"da\":\"...\",\"uk\":\"...\"}]}\n" +
            "Правила: forms — для дієслова рівно 4 рядки: Інфінітив, Теперішній, Минулий і «Førnutid / førdatid» у вигляді «har / havde spist» (або «er / var gået»), інших часів не додавай; " +
            "для іменника: Однина, Однина, означена, Множина, Множина, означена; для прикметника: en-форма, et-форма, множина й означена форма, " +
            "вищий ступінь, найвищий ступінь; для інших частин мови порожній масив. $examples phrases — 3–5 частих сполучень або сталих виразів. " +
            "Рівень A2–B1, природна сучасна данська, кожен приклад з точним перекладом. Кілька значень розділяй комами, без «;» і «/».$JSON_ONLY"
    }

    fun parseWordDetails(reply: String): WordDetails {
        val obj = AiText.parseJsonLoose(reply) as? JsonValue.Obj ?: throw AiException(AiErrorKind.BAD_RESPONSE)
        val details = ProgressCodec.decodeDetails(obj)
        if (details.examples.isEmpty()) throw AiException(AiErrorKind.BAD_RESPONSE)
        return details.copy(forms = details.forms.take(MAX_FORMS), examples = details.examples.take(MAX_EXAMPLES), phrases = details.phrases.take(MAX_PHRASES))
    }

    /**
     * New words for [topic]. In a part-of-speech group (verbs, adjectives, small words) only that part of speech
     * comes back, never phrases; in «Корисні вирази» only phrases; elsewhere words and a few phrases.
     */
    fun newWordsPrompt(topic: String, existing: List<Word>, group: String = ""): String {
        val known = existing.joinToString(", ") { it.display }
        val ask = when (group) {
            in PARTS_OF_SPEECH -> "Дай 12 нових данських слів рівня A2–B1 для теми «$topic» (розділ «$group»), яких немає в цьому списку: $known. " +
                "Кожне слово мусить бути саме тим, що в назві теми: ${PARTS_OF_SPEECH.getValue(group)} " +
                "Жодних речень, виразів, питань чи фраз з інших частин мови. Поверни ЛИШЕ JSON-масив рядків у форматі " +
                "\"данське|переклад українською\", наприклад [\"fordi|тому що\",\"selvom|хоча\"]."
            PHRASES -> "Дай 10 нових корисних данських виразів рівня A2–B1 на тему «$topic», яких немає в цьому списку: $known. " +
                "Лише короткі готові фрази чи речення, які справді кажуть у житті (наприклад «Kan jeg få en kvittering?»). " +
                "Поверни ЛИШЕ JSON-масив рядків у форматі \"данське|переклад українською\"."
            else -> "Дай 8 нових данських слів і 4 корисні вирази рівня A2–B1 на тему «$topic», яких немає в цьому списку: $known. " +
                "Вирази — короткі готові фрази чи речення, які справді кажуть у такій ситуації (наприклад «Kan jeg få en kvittering?»). " +
                "Для іменників став en або et. Поверни ЛИШЕ JSON-масив рядків у форматі \"данське|переклад українською\", " +
                "наприклад [\"en bil|автомобіль\",\"at køre|їхати\",\"Hvor ligger stationen?|Де вокзал?\"]."
        }
        return "$TEACHER\n$ask$JSON_ONLY"
    }

    /** Groups whose topics are one part of speech, and how the AI should keep to it. */
    val PARTS_OF_SPEECH = mapOf(
        "Дієслова" to "лише дієслова, в інфінітиві з at (наприклад «at vaske»).",
        "Прикметники" to "лише прикметники в основній формі (наприклад «glad»).",
        "Службові слова" to "лише слова цієї групи — наприклад, у темі «Сполучники» тільки сполучники, у «Прийменниках» тільки прийменники.",
    )

    private const val PHRASES = "Корисні вирази"

    /** Whether new words for a topic of [group] must be single words, not phrases or sentences. */
    fun wordsOnly(group: String): Boolean = group in PARTS_OF_SPEECH

    /** A sentence or a question, not a word: ends with . ? ! or runs over four words. */
    fun isPhrase(danish: String): Boolean = danish.trimEnd().lastOrNull() in setOf('.', '?', '!') || danish.split(' ').count { part -> part.any(Char::isLetter) } > MAX_WORDS_IN_WORD

    private const val MAX_WORDS_IN_WORD = 4

    /**
     * Words as "danish|ukrainian", or "danish|ukrainian|topic" when the AI was asked to pick one of [topics]:
     * a topic it names from that list is kept, anything else falls back to [topic].
     */
    fun parseNewWords(reply: String, topic: String, topics: Collection<String> = emptyList()): List<Word> {
        val items = (AiText.parseJsonLoose(reply) as? JsonValue.Arr)?.items ?: throw AiException(AiErrorKind.BAD_RESPONSE)
        return items.mapNotNull { item ->
            val text = (item as? JsonValue.Str)?.value ?: return@mapNotNull null
            val parts = text.split("|").map { it.trim() }
            if (parts.size !in 2..3 || parts[0].isEmpty() || parts[1].isEmpty()) return@mapNotNull null
            val match = Regex("^(en|et) (.+)$").find(parts[0])
            val danish = match?.groupValues?.get(2) ?: parts[0]
            val picked = parts.getOrNull(2)?.takeIf { it in topics } ?: topic
            Word(danish, TextTools.tidyMeaning(parts[1]), picked, Article.fromText(match?.groupValues?.get(1)), isCustom = true)
        }
    }

    /** Fixes what the phone's text recognizer got wrong in a photographed Danish text; plain text back. */
    fun ocrFixPrompt(text: String): String =
        "Нижче текст, розпізнаний з фото данського тексту. Розпізнавач не знає данської: він плутає ø з o, å з a чи à, " +
            "æ з ae чи e, схожі літери (b і d, l і I, rn і m), рве і злипає слова. Виправ лише такі помилки розпізнавання, " +
            "збережи рядки, нічого не перекладай, не додавай і не пояснюй. Поверни лише виправлений данський текст.\n\n" +
            text.take(MAX_PHOTO_TEXT * 2)

    /** Dictionary forms and translations for words the learner picked from a photographed text. Parse with [parseNewWords]. */
    fun photoWordsPrompt(words: List<String>, text: String, topics: List<String> = emptyList()): String {
        // With topics, the AI also says where each word belongs, so it lands among words like it.
        val format = if (topics.isEmpty()) {
            "\"словникова форма|переклад українською\" у тому ж порядку, наприклад [\"en bil|автомобіль\",\"at køre|їхати\"]."
        } else {
            "\"словникова форма|переклад українською|тема\" у тому ж порядку, де тема — точна назва з цього списку, " +
                "до якої слово найкраще підходить, або порожньо, якщо жодна не підходить: ${topics.joinToString("; ")}. " +
                "Наприклад [\"en bil|автомобіль|Транспорт\",\"en plast|пластик|Дім і побут\",\"at tænke|думати|\"]."
        }
        return "$TEACHER\nСтудент вибрав із данського тексту слова: ${words.joinToString(", ")}. " +
            "Для кожного слова дай словникову форму (іменник в однині з en або et, дієслово в інфінітиві з at, прикметник у базовій формі) " +
            "і переклад українською в тому значенні, в якому слово вжито в тексті. " +
            "Поверни ЛИШЕ JSON-масив рядків у форматі $format\n\nТекст:\n${text.take(MAX_PHOTO_TEXT)}$JSON_ONLY"
    }

    /** Gap tasks for one grammar rule, so practising a rule has more than its few example sentences. */
    fun rulePracticePrompt(rule: GrammarRule, level: String, count: Int = RULE_TASKS): String =
        "Склади $count різних завдань «встав слово» данською (рівень $level) ТІЛЬКИ на це правило:\n" +
            "«${rule.title}»: ${rule.body}\n" +
            "Приклади: ${rule.examples.joinToString("; ") { it.danish.replace("*", "") }}\n" +
            "Кожне завдання — природне речення з одним пропуском ___ на місці слова, яке перевіряє саме це правило; " +
            "три неправильні варіанти, які в це речення точно НЕ підходять; переклад речення українською; коротке пояснення українською. " +
            "Поверни ЛИШЕ JSON-масив [{\"gap\":\"Речення з ___.\",\"answer\":\"слово\",\"wrong\":[\"...\",\"...\",\"...\"],\"uk\":\"...\",\"why\":\"...\"}]$JSON_ONLY"

    /** The AI's gap tasks as questions; any task that does not check out (no gap, the answer among the wrong ones…) is dropped. */
    fun parseRulePractice(reply: String, rule: GrammarRule): List<ChoiceQuestion> {
        val list = AiText.parseJsonLoose(reply) as? JsonValue.Arr ?: throw AiException(AiErrorKind.BAD_RESPONSE)
        return list.items.mapNotNull { item ->
            val o = item as? JsonValue.Obj ?: return@mapNotNull null
            val gap = o.strOrNull("gap")?.trim().orEmpty()
            val answer = o.strOrNull("answer")?.trim().orEmpty()
            val wrong = o.strings("wrong").map { it.trim() }.filter { it.isNotEmpty() && !it.equals(answer, ignoreCase = true) }.distinct().take(3)
            if (gap.split("___").size != 2 || answer.isEmpty() || wrong.size < 2) return@mapNotNull null
            val uk = o.strOrNull("uk")?.trim().orEmpty()
            ChoiceQuestion(
                tag = rule.title,
                prompt = gap,
                hint = uk.ifEmpty { null },
                options = (wrong + answer).shuffled(),
                answer = answer,
                speak = gap.replace("___", answer),
                explanation = listOf(uk, o.strOrNull("why")?.trim().orEmpty()).filter { it.isNotEmpty() }.joinToString("\n\n").ifEmpty { null },
            )
        }
    }

    /** Asks for the level of each of [words]: 1 = A1–A2, 2 = A2–B1, 3 = B2+. One word per line, «- danish». */
    fun levelsPrompt(words: List<Word>): String =
        "$TEACHER\nВизнач рівень кожного данського слова чи виразу: 1 — A1–A2 (найчастіші, побутові), 2 — A2–B1, 3 — B2+ (рідкісні, абстрактні, фахові). " +
            "Поверни ЛИШЕ JSON-об’єкт {\"слово точно як у списку\": рівень}.\n" + words.joinToString("\n") { "- ${it.danish} (${it.ukrainian})" } + JSON_ONLY

    /** The levels from [levelsPrompt]'s reply, by word; a reply that is not an object is an error. */
    fun parseLevels(reply: String): Map<String, Int> {
        val obj = AiText.parseJsonLoose(reply) as? JsonValue.Obj ?: throw AiException(AiErrorKind.BAD_RESPONSE)
        return obj.fields.mapNotNull { (k, v) -> (v as? JsonValue.Num)?.value?.toInt()?.let { k to it } }.toMap()
    }

    fun examplePrompt(word: Word): String =
        "Склади одне коротке речення данською (рівень A2–B1) зі словом «${word.display}» і дай його переклад українською. " +
            "Поверни ЛИШЕ JSON {\"da\":\"...\",\"uk\":\"...\"}$JSON_ONLY"

    fun parseExample(reply: String): Example {
        val obj = AiText.parseJsonLoose(reply) as? JsonValue.Obj ?: throw AiException(AiErrorKind.BAD_RESPONSE)
        return try {
            Example(obj.str("da"), obj.str("uk")).takeIf { it.danish.isNotBlank() && it.ukrainian.isNotBlank() }
                ?: throw AiException(AiErrorKind.BAD_RESPONSE)
        } catch (e: app.danskly.core.json.JsonException) {
            throw AiException(AiErrorKind.BAD_RESPONSE, e)
        }
    }

    fun checkWritingPrompt(task: WritingTask, text: String): String =
        "$TEACHER\n\nЗавдання: ${task.task}\n\nТекст студента:\n$text\n\n" +
            "Зроби: 1) коротка оцінка; 2) помилки у форматі «фрагмент → виправлення → пояснення»; 3) виправлена версія данською; 4) дві поради для тесту."

    fun translatePrompt(text: String): String = "Переклади українською, без коментарів:\n\n$text"


    private const val MAX_FORMS = 12
    private const val MAX_EXAMPLES = 10
    private const val MAX_PHRASES = 6
    private const val MAX_PHOTO_TEXT = 1500
}
