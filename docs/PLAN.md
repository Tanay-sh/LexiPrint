# Lexiprint plan (DRAFT, waiting for the student's OK)

Source of truth for the build = SPEC.md (the brief) + this file (approved changes to it).
When the plan is approved, move section 1 into PROGRESS.md as "Approved deviations".

## 1. Changes to the brief (each verified by running code, fetching data, or reading docs)

| # | Problem found | What the plan does |
|---|---|---|
| D1 | `reverse("fear of small spaces")` cannot reach the top 3 from real API text. The API's claustrophobia entry is only "The fear of closed, tight places." (no example, no synonyms). Measured: top 3 in 1 of 12 scoring setups. Plain TF-IDF sums also lose to short entries. | TF-IDF with cosine (length) normalisation. A hand-written, labelled "curated" example for claustrophobia. Two tests: (a) real API text + "fear of closed places" -> rank 1; (b) fixture with the curated sentence + "fear of small spaces" -> top 3. VIVA.md states the limit: TF-IDF cannot link "small" to "tight". Synonym expansion made it worse (rank 3-18), so it is not used. |
| D2 | "Examples on every word card" is impossible from the API alone. 97% of common words have at least one example, but only 45% of senses do, and 4 of 13 rarer words have none. | Card shows the first sense that has an example. Curated examples for showcase words. Otherwise "No example yet - add one". Importer skips "(heading)..." and ":"-ending senses. |
| D3 | Stage 1 hole: plain Levenshtein counts a swap as 2, so radius 1 (<=4 letters) misses teh->the, adn->and, taht->that. Their Metaphone buckets differ too (teh=T, the=0). | Add an adjacent-swap probe: n-1 HashMap lookups. BK-tree stays pure Levenshtein. |
| D4 | With transposition 0.7 > keyboard-neighbour 0.5, "ot" ranks "to" 4th, behind it/or/pt. | Transposition 0.4. Personal cost = base x max(0.25, 1/(1+0.5 x count)) (floor is relative, so it still differentiates). Values live in Costs.java, shown in UI, validated in M4 on a 25-typo set. |
| D5 | Fingerprint extraction is asymmetric: the DP makes both missing AND extra doubled letters cheap. All 8 demo pairs are transpositions, so a heatmap fed only by substitutions would be blank. | Add EXTRA_DOUBLE ("untill"). Heatmap cell (typed x, intended y): SUB adds (x,y); TRANSPOSE xy->yx adds (x,y) and (y,x). MISSING/EXTRA/doubles appear only in the habits list. |
| D6 | Favorites are per profile (M1) but profiles were M5. | Profiles (name only) and the header switcher move into M1. Fingerprint stays in M5. UI label: "Demo profiles - no login, no security". |
| D7 | Part-of-speech categories: storing them in word_categories copies meanings.part_of_speech and goes stale on edit. (This is NOT a 3NF violation; word_categories is all-key.) | POS categories are derived from meanings. `categories` holds custom ones only. A custom name equal to a POS name -> 409. Words get a `categories[]` field so custom categories can actually contain words. |
| D8 | MySQL's default collation utf8mb4_0900_ai_ci treats cafe = café, a Java HashMap does not. | Words are lowercase, a-z plus internal space, hyphen, apostrophe. Validation rejects the rest; the importer skips them. |
| D9 | A word-level blocklist is not enough. Sampled 13 common words: 27 sexual/vulgar senses and 27 synonyms on everyday words (big -> "busty", tool, nut, head, come...). The API strips "vulgar/slang" labels. | `data/blocked_stems.txt` (~40 stems). Importer drops any sense whose definition/example matches, any synonym that matches, and the whole POS-level synonym list when a sense in that POS block was dropped. Every drop is logged for a skim. Demo uses vetted showcase words. |
| D10 | Licences. Free Dictionary API data is Wiktionary text (API labels it CC BY-SA 3.0; Wiktionary itself is now CC BY-SA 4.0 + GFDL). Audio clips carry their own Commons licences (BY-SA 3.0 / 4.0, BY 3.0 US). Share-alike covers the data, not your Java code (CC FAQ: adaptations, not aggregations). | `words.audio_credit` column shown next to the play button. Credits in README, site footer and a header comment in seed.sql: Free Dictionary API + Wiktionary contributors (CC BY-SA), Wikimedia Commons audio (per-file licence), word list (below). |
| D11 | API reality: 450 requests / 5 min / IP (fixed windows). Parallel bursts get Cloudflare 429s. Seen: TLS errors, outages (reported 2025-10, 2026-08, 2026-09, 2026-10), repo dormant since 2023-01. Common words 404: be, for, look, every. | Importer: 1 request/s, retry with backoff on 429 / 5xx / network errors, caches 404 bodies too, resumable. About 65 min for ~3,800 words, once. seed.sql is committed, so the demo never needs the API. |
| D12 | Benchmark expectations, measured on 5,000 real words (200 random misspellings, BK == brute force on every query): BK-tree needs 25% of brute-force distance computations at the pipeline radius (about 3.6x faster). At 50k words: 25.7x fewer at radius 1, 4.1x at radius 2. Prefix: TreeMap.subMap 0.42 us beats the Trie 2.1 us. | Benchmark reports what it measures. VIVA.md explains: the Trie's real strengths are char-by-char autocomplete, shared prefixes, and cost independent of N; in-memory subMap is simply very fast. |
| D13 | Loading SQL on Windows: PowerShell 5.1 piping turns IPA (/fəˈnɛtɪk/) into "?"; Workbench 8.0.47 "Run SQL Script" has charmap issues; mysql.exe is not on PATH. | `com.lexiprint.tools.InitDb` runs schema.sql + seed.sql through JDBC, reading files as UTF-8. Seed files start with `/*!40101 SET NAMES utf8mb4 */;` so Workbench also works. |
| D14 | Connector/J 26.x documents support for MySQL 8.4+; you run 8.0.46. JDK 17 on Windows defaults to cp1252 (UTF-8 default only from JDK 18). | Connector/J 9.7.0. `maven.compiler.release=17`, `project.build.sourceEncoding=UTF-8`, every file read/write passes StandardCharsets.UTF_8. |
| D15 | "Custom exceptions must be unchecked" is too strong (a checked subclass of ServletException compiles). | Still RuntimeException subclasses: ApiServlet catches them in one place and the servlet methods stay clean. |

Review suggestions I accepted: ?profile= everywhere (no nested paths to parse), 13 route groups instead of 27 routes,
5 unread columns and 1 unread index dropped, `/api/explain` returns plain + weighted in one response.
Rejected after testing: "rebuild every index on each write" (incremental `index()/unindex()` is only ~30 lines and startup reuses `index()`).

## 2. Environment (checked)
- Windows 11, JDK 25.0.3 Temurin, Git 2.54, MySQL 8.0.46 running on 3306, Workbench 8.0.47, port 8080 free.
- Maven: IntelliJ's bundled 3.9.16 works with JDK 25 at
  `C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd` (nothing to install; README also gives the standard install).
- C: drive has about 70 MB free (D: 133 GB). The Maven cache (~100 MB) must go on D: until C: is cleaned: `MAVEN_ARGS=-Dmaven.repo.local=D:\m2`.
- PowerShell 5.1 gotcha: quote Maven -D args: `mvn compile exec:java "-Dexec.mainClass=com.lexiprint.seed.SeedImporter"`.

## 3. Libraries (latest stable on Maven Central, checked)
tomcat-embed-core 11.0.29 (includes the Jakarta Servlet 6.1 API), mysql-connector-j 9.7.0, gson 2.15.0,
junit-jupiter 5.14.5 (test; JUnit 6 exists, brief says 5), maven-surefire-plugin 3.6.1, exec-maven-plugin 3.7.0.
Tomcat setup facts (tested): `addContext("", <ABSOLUTE path to src/main/webapp>)` (relative fails), call `tomcat.getConnector()` (else nothing listens), `tomcat.getServer().await()`.

## 4. Package layout
```
pom.xml  config.example.properties  (config.properties is gitignored)  SPEC.md CLAUDE.md PROGRESS.md README.md
db/        schema.sql  seed-mini.sql (M1, ~20 words)  seed.sql (M2)  demo_profiles.sql (M5)  setup_user.sql
data/      common_words.txt  showcase_words.txt ("word | curated example")  blocked_stems.txt  cache/ (gitignored)
docs/      PLAN.md ARCHITECTURE.md ER.md VIVA.md DEMO.md
src/main/java/com/lexiprint/
  App.java              read config, DictionaryService.load(), start Tomcat, register servlets
  model/                WordEntry, Meaning, Suggestion, Alignment(+Step), Profile
  algo/                 Costs (all constants + personal-cost formula), Keyboard (adjacency built from row strings),
                        Levenshtein (int, for BK-tree), WeightedDistance (OSA DP + backtrace; align(typed,intended,plain,habits)),
                        Trie (also used reversed for rhymes), BKTree (soft-delete + rebuild), PhoneticEncoder (interface),
                        Soundex, Metaphone, MergeSort, ReverseIndex (tokenise, stopwords, stemmer, TF-IDF cosine), WordGraph (adjacency + BFS)
  dao/                  Db (connection from config), WordDao, CategoryDao, ProfileDao, TypoDao
  service/              DictionaryService (all indexes, ReentrantReadWriteLock, DB sync; load(List<WordEntry>) so tests need no MySQL),
                        SuggestionService (pipeline; takes habits/history maps), FingerprintService, BenchmarkService
  web/                  ApiServlet (abstract, extends HttpServlet: JSON helpers, ?profile= helper, exception -> 400/404/409) + one servlet per route
  exception/            ValidationException, WordNotFoundException, DuplicateWordException (RuntimeException)
  tools/                InitDb (CLI: schema.sql + seed via JDBC, UTF-8)
  seed/                 SeedImporter (CLI: HttpClient + Gson, throttle, retry, cache, export seed.sql)
src/main/webapp/        index.html (hash routing)  css/style.css  js/api.js app.js + one js file per page
src/test/java/...       one test class per algorithm (no DB needed)
```
Anagram index and phonetic buckets are plain `HashMap<String, Set<String>>` fields in DictionaryService.

## 5. Schema (InnoDB, utf8mb4, 3NF)
```
words(id PK, word VARCHAR(64) UNIQUE, phonetic VARCHAR(128) NULL, audio_url VARCHAR(255) NULL, audio_credit VARCHAR(255) NULL,
      soundex_code CHAR(4) INDEX, metaphone_code VARCHAR(16) INDEX, frequency_rank INT NULL)
meanings(id PK, word_id FK->words CASCADE, part_of_speech VARCHAR(32) INDEX, definition TEXT)       -- order = id
examples(id PK, meaning_id FK->meanings CASCADE, sentence TEXT, source ENUM('api','curated','user'))
categories(id PK, name VARCHAR(40) UNIQUE)                                                           -- custom only
word_categories(word_id FK CASCADE, category_id FK CASCADE, PK(word_id, category_id), INDEX(category_id))
word_relations(word_id FK CASCADE, related_word VARCHAR(64), relation ENUM('synonym','antonym'), PK(word_id, related_word, relation))
profiles(id PK, name VARCHAR(40) UNIQUE)
favorites(profile_id FK CASCADE, word_id FK CASCADE, PK(profile_id, word_id))
typo_log(id PK, profile_id FK CASCADE, typed VARCHAR(64), chosen VARCHAR(64), created_at, INDEX(profile_id, typed))
confusion_stats(profile_id FK CASCADE, kind ENUM('SUB','TRANSPOSE','MISSING','EXTRA','MISSING_DOUBLE','EXTRA_DOUBLE'),
                typed_part VARCHAR(2), intended_part VARCHAR(2), count INT, PK(profile_id, kind, typed_part, intended_part))
```
- `related_word` and `typo_log.chosen` are text, not FKs: a synonym may not be in the dictionary, and history must survive deleting a word.
- `confusion_stats` is a deliberate summary of `typo_log` (recomputable); explained in ER.md.
- schema.sql: `CREATE DATABASE IF NOT EXISTS lexiprint`, then `DROP TABLE IF EXISTS` for each table. It wipes profiles/favorites (README warns).
- Indexes and the query that justifies each (EXPLAIN pasted into ER.md as each query appears):
  words.word (exact), soundex/metaphone (M4 bucket lookup + M9 benchmark), meanings.part_of_speech (POS category), word_categories(category_id) (custom category),
  typo_log(profile_id, typed) (history boost).

## 6. API (JSON; errors `{"error","status"}`; profile = `?profile=<id>`, no auth)
| Route | Servlet | M |
|---|---|---|
| GET /api/words/{word}; GET /api/words?letter=&page=&size=&sort=alpha\|freq\|length; POST /api/words; PUT,DELETE /api/words/{word} | WordServlet | 1 |
| GET /api/categories (POS + custom, with counts); GET /api/categories?name=&page=; POST /api/categories | CategoryServlet | 1 |
| GET,POST /api/profiles | ProfileServlet | 1 |
| GET /api/favorites?profile=; PUT,DELETE /api/favorites?profile=&word= | FavoriteServlet | 1 |
| GET /api/prefix?q=&limit= | PrefixServlet | 3 |
| GET /api/search?q=&profile= (exact word, or top-5 suggestions) | SearchServlet | 3-5 |
| GET /api/lab?q= -> {soundex, metaphone, anagrams, rhymes} (M4 first two, M8 the rest) | LabServlet | 4 |
| GET /api/fingerprint?profile=; POST {typed,chosen} logs a click; DELETE resets | FingerprintServlet | 5 |
| GET /api/explain?typed=&word=&profile= -> {plain, weighted, codes} | ExplainServlet | 6 |
| GET /api/reverse?q=&limit= | ReverseServlet | 7 |
| GET /api/graph?word= (neighbours with relation + inDictionary); GET /api/graph?from=&to= (BFS path + nodes explored) | GraphServlet | 8 |
| POST /api/benchmark {kind: fuzzy\|prefix\|exact, n} | BenchmarkServlet | 9 |

## 7. Costs (algo/Costs.java; initial values)
insert/delete 1.0, substitute 1.0, QWERTY-neighbour substitute 0.5, transposition 0.4, doubled-letter slip 0.4.
Personal = base x max(0.25, 1/(1 + 0.5 x count)). Phonetic-match bonus 0.3. Same-typo history boost 1.0.
Candidates with weighted distance > 2.0 are dropped (history picks are always kept); tie-break frequency_rank (nulls last), then alphabetical.
Fingerprint extraction uses base costs (keyboard + doubled, NOT personal). Keyboard adjacency generated from rows "qwertyuiop","asdfghjkl","zxcvbnm" with the real half-key stagger.
Demo profiles (demo_profiles.sql): "Asha" ie->ei x3 (recieve, cieling, decieve), "Ben" er->re x3 (fier, hier, wier).
Typo "wierd": Asha -> weird (personal 0.16), Ben -> wired (personal 0.16), no profile -> weird (frequency). A test recomputes confusion_stats from typo_log.
Pinned in showcase_words.txt so the demo cannot break: weird, wired, receive, ceiling, deceive, fire, hire, wire, test, rest, best, phonetic, claustrophobia, serendipity, petrichor, ephemeral.

## 8. Concurrency and sync
ReentrantReadWriteLock in DictionaryService. Reads take the read lock. A write takes the write lock, commits the DB transaction first, then updates indexes (SQL fails -> indexes untouched).
`index(WordEntry)` and `unindex(String word)` are the only per-index code paths; startup calls `index()` for every loaded word, update = unindex(old) then index(new).
BK-tree: soft-delete set; rebuilt when tombstones exceed 10%; re-adding a deleted word clears the tombstone. WordGraph is rebuilt on every write (edges depend on other words; ~20k edges, trivial).
Profiles, favorites and typo logs are DB-only.

## 9. Milestones (each: runnable, `mvn test` green, docs updated, PROGRESS.md ticked, commit, 2-3 viva questions)
Rules: the nav shows only finished pages; DEMO.md is rewritten each milestone for finished features only; every algorithm gets a <=5-line explanation + worked example BEFORE it is coded and a VIVA.md entry when done.
- M0  you approve this plan; set up MySQL user + config.properties; git init.
- M1  pom, App + embedded Tomcat, schema.sql, seed-mini.sql, InitDb, DAOs, DictionaryService (HashMap, TreeMap, lock), CRUD + validation + exceptions,
      exact lookup, browse (letter bar, pagination, sort via Comparator chains + MergeSort), categories, profiles + favorites, UI shell (serif headwords, paper/accent tokens, dark mode, footer credits, "Demo profiles" label),
      pages Search(exact) / Browse / Categories / Favorites / Manage. README, ARCHITECTURE, ER, VIVA, DEMO first versions. Tests: MergeSort, validation.
- M2  SeedImporter + word list + showcase + blocked stems -> db/seed.sql. GATE: I show the word list source + licence and wait for your OK before downloading. Test: parse a cached sample JSON.
- M3  Trie + autocomplete, Levenshtein, BK-tree (+ soft delete), swap probe, basic suggestions. Tests: kitten/sitting=3, BK == brute force on 200 random misspellings, Trie.
- M4  Keyboard, WeightedDistance, PhoneticEncoder + Soundex + Metaphone, phonetic-bucket recall, two-stage ranking, Word Lab sounds-like. Tests: test/rest/best, P532/F532/FNTK, 25-typo ranking set.
- M5  Typo log, extraction, confusion_stats, personal costs, history boost, Fingerprint page, demo_profiles.sql. Tests: recieve/receive = one ie->ei transposition, cost monotonic + floor, Asha vs Ben.
- M6  /api/explain + animated DP table (speed slider), path, steps, plain/weighted toggle, codes.
- M7  ReverseIndex (stopwords, stemmer rules documented as simplified, TF-IDF cosine, field weights definitions 1.0 / synonyms 0.7 / examples 0.5), highlights, breakdown. Tests D1(a),(b).
- M8  Anagrams, rhymes ("spelling-based rhymes"), WordGraph + radial SVG + BFS. Tests: anagram, rhyme order, BFS path.
- M9  Benchmark service + page (warm-up, medians, SVG/CSS bars). Optional big list (SCOWL size 80 or Moby Words II, both verified) only after a licence gate.
- M10 Projector/responsive/motion polish, final docs, demo rehearsal.

## 10. Data sources (proposed; the final licence check runs at the M2 gate)
- Definitions: Free Dictionary API (Wiktionary text, CC BY-SA). Audio: Wikimedia Commons, per-file licence.
- Headwords: NGSL 1.2 (2,809 lemmas) + NAWL 1.2 (957 academic words) = 3,766 unique words, frequency-ranked, CC BY-SA 4.0 (Browne, Culligan & Phillips).
- Rejected: dwyl/english-words (Unlicense file contradicts its README), SUBTLEX-US ("research purposes" only), wordfreq (data frozen, README forbids CSV conversion), Leipzig (licence unverifiable), hermitdave (subtitle-licence unverified, web junk).
