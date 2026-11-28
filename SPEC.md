# PROJECT: "Lexiprint" - a dictionary that learns how YOU misspell, and shows its work

## Context
I'm a first-year B.Tech CSE student. This is my Java evaluation project
("Dictionary and Word Suggestion Tool"). I will be examined in a viva on every
part, so all code must be something a first-year student can read, explain and
defend. Clarity beats cleverness.
- My Java course covered: classes/objects, inheritance, interfaces, exception
  handling, Strings, 2D arrays, ArrayList/LinkedList, Map/Set.
- I know MySQL + MySQL Workbench (ER diagrams, normalization, SQL) and basic
  JavaScript (DOM, closures, array methods).
If anything in this brief is technically wrong or a bad idea, tell me BEFORE building it.

## Official brief (all of it must be satisfied)
- Web dictionary: search words, view meanings, example sentences, categories
- Add / update / delete entries; exact lookup; prefix search; browse A-Z
- Search by category; spelling suggestions (edit distance / prefix); favorites
- HTML + CSS UI; Java does searching, prefix matching and suggestion algorithms;
  JDBC + MySQL stores words, meanings, examples, categories
- Marked on: WordEntry class, HashMap/TreeMap, Trie, string algorithms + edit
  distance, sorting, JDBC storage with indexed lookup

## Stack (fixed - ask me before adding anything else)
- Java 17+ (use whatever JDK I have), Maven
- Jakarta Servlets on EMBEDDED Tomcat, so the whole app starts with one command
- MySQL 8 via plain JDBC: PreparedStatement everywhere, try-with-resources, no ORM
- Gson for JSON, JUnit 5 for tests
- Frontend: plain HTML + hand-written CSS + vanilla JS (fetch). No frameworks,
  no CSS libraries, no chart/graph libraries.
- HARD RULE: libraries are only for plumbing. Every algorithm and data structure
  (Trie, BK-tree, edit distances, Soundex, Metaphone, TF-IDF index, BFS, anagram
  index, merge sort) is hand-written in Java. JS only fetches and renders - no
  algorithm logic in the browser.
- DB credentials in config.properties (gitignored) + a config.example.properties

## Architecture
- MySQL is the source of truth. On startup, load into in-memory indexes:
  HashMap (exact), TreeMap (A-Z browse), Trie (prefix), reversed-word Trie (rhymes),
  BK-tree (fuzzy), HashMap<phoneticCode, words>, HashMap<sortedLetters, words>
  (anagrams), inverted index (reverse dictionary), adjacency list (word graph).
- One DictionaryService keeps the DB and every index in sync on add/update/delete.
  Servlets are multi-threaded, so guard the indexes with a ReadWriteLock.
- BK-trees can't delete cheaply: soft-delete set + rebuild; explain why in VIVA.md.
- Custom exceptions (WordNotFoundException, DuplicateWordException,
  ValidationException) -> JSON errors with correct HTTP codes (404 / 409 / 400).
- Use my course topics naturally (servlets extend HttpServlet = inheritance +
  overriding; a PhoneticEncoder interface with Soundex/Metaphone implementations;
  2D arrays for DP tables; Map/Set everywhere) and point each one out in VIVA.md.

## Database (3NF)
At minimum: words (word UNIQUE, phonetic text, audio_url, soundex_code + metaphone_code
INDEXED, frequency_rank), meanings (part_of_speech, definition), examples, categories,
word_categories, word_relations (synonym/antonym), profiles, favorites, typo_log,
confusion_stats. Foreign keys with ON DELETE CASCADE. Part of speech becomes an
automatic category; users can also create custom categories.

## Features
### Core (from the brief)
WordEntry model; add/update/delete with validation; case-insensitive exact lookup;
A-Z browse (letter bar + pagination); Trie prefix search; search by category;
favorites per profile; examples on every word card; pronunciation audio button
when an audio URL exists (online only); sorting options using Comparator chains
plus ONE hand-written merge sort I can explain.

### 1. Personal Typo Fingerprint (the headline feature)
- Lightweight profiles: just a name, no passwords (a demo feature, not auth - say so in the UI).
- When a search misses and I click a suggestion, log (profile, typed, chosen).
- Backtrace the edit alignment typed -> chosen and extract operations: substitution
  x->y, transposition xy->yx, missing letter, extra letter, missing double letter.
  Count them per profile in confusion_stats. Extract with the NON-personalised
  alignment so the learning doesn't feed on itself.
- Personal cost = base cost reduced by how often I've made that mistake
  (monotonic, with a floor; formula lives in ONE constants class and is shown in the UI).
  Costs are directional: they model typed -> intended.
- If this profile typed this exact string before and chose X, X gets a strong boost.
- "My Fingerprint" page: 26x26 heatmap (typed letter vs intended letter), top habits
  in plain English ("you type 'ie' for 'ei' - 4 times"), history, reset button.
- Demo data: two profiles that get DIFFERENT top suggestions for the same typo.

### 2. Keyboard-aware edit distance
Weighted Damerau-Levenshtein (optimal string alignment). QWERTY-neighbour
substitutions are cheaper (build the adjacency from the keyboard row strings,
don't hand-type a table), a transposition costs less than two substitutions,
doubled-letter slips are cheap. Plain Levenshtein puts "rest" and "best" at the
same distance from "test"; the weighted one must rank "rest" closer (r/t are neighbours).

### 3. "Why this suggestion?" visualizer
Backend returns the full DP matrix, the backtrace path, and each step's operation
+ cost + reason (standard / keyboard neighbour / your habit xN / doubled letter).
Frontend animates the table filling (speed slider), highlights the path, lists the
steps in plain English, has a plain-vs-weighted toggle, and shows both words'
Soundex + Metaphone codes.

### 4. Reverse dictionary
Describe it, get the word ("fear of small spaces" -> claustrophobia). Inverted index
over definitions (examples and synonyms at lower weight), stopwords, light suffix
stemming (document the rules, admit it's simplified), TF-IDF scoring. Results
highlight matched terms and have an expandable per-term score breakdown.

### 5. Sounds-like search
Hand-written Soundex AND Metaphone (Philips' original rules; simplify where needed and
document the rule table). Codes precomputed, stored in indexed columns, bucketed in a HashMap.
Must hold, and be shown in the UI: Soundex("phonetic")=P532 vs Soundex("fonetik")=F532
(miss - Soundex keeps the first letter), while Metaphone gives FNTK for both (hit).

### 10. Anagrams & rhymes
Anagrams: HashMap keyed by sorted letters. Rhymes: reversed-word Trie, ranked by
shared-ending length then frequency. Label honestly as spelling-based rhymes.

### 13. Word graph
Undirected adjacency list from synonyms/antonyms. Radial SVG view (centre word,
neighbours around it, click to re-centre; synonym/antonym edges styled differently;
words not in the dictionary greyed out). BFS "connect two words" finder that shows
the path and how many nodes it explored.

### 14. BK-tree + benchmark panel
CRITICAL: the BK-tree must use PLAIN integer Levenshtein, because it needs a true metric
(triangle inequality). The weighted/personal distance is NOT a metric (directional costs,
OSA transpositions), so using it inside the BK-tree would silently drop valid candidates.
Benchmark page: brute force vs BK-tree on N random misspellings (median time AND number
of distance computations); Trie vs TreeMap.subMap vs indexed SQL LIKE 'pre%' for prefix
search; HashMap vs indexed SQL SELECT for exact lookup. Warm-up runs, report medians,
draw bars in plain SVG/CSS. Optional: load a big plain word list (no definitions) only
for the benchmark, to show scaling.

### 15. Seed importer
Separate CLI main class. Reads a frequency-ranked common-English word list
(~3000-5000 words) + a curated showcase_words.txt (demo words: claustrophobia,
serendipity, petrichor, ephemeral, ...), fetches each from the Free Dictionary API
(api.dictionaryapi.dev, no key needed), politely throttled with retry/backoff, caches
raw JSON in data/cache (never re-fetch, resumable, skip 404s), then exports db/seed.sql.
The demo must run fully OFFLINE from schema.sql + seed.sql. Before using any word list,
tell me its source and license; credit all data sources in the README and site footer.
Also make a ~20-word hand-made seed for M1.

## Suggestion pipeline (wire it exactly like this)
  typed --> exact HashMap hit? --yes--> show the word
               | no
               v
  STAGE 1 - recall: BK-tree (plain Levenshtein, radius 1 if <=4 letters, else 2)
                    + same Metaphone bucket + this profile's past typo->choice
               v
  STAGE 2 - rank:   weighted distance (keyboard + personal costs)
                    minus phonetic-match bonus, frequency_rank as tie-break
               v
  top 5, each with a "Why?" button --> clicking one logs the typo -> fingerprint updates

## UI
Distinctive, responsive, hand-written CSS. Direction: a modern take on a printed
dictionary - serif headwords, clean sans-serif UI, warm paper tones, one strong accent
colour, subtle motion, dark mode. Must stay readable on a classroom projector.
Pages: Search (word card + "Did you mean?"), Browse A-Z, Categories, Favorites, Reverse,
Word Lab (sounds-like / anagrams / rhymes), Graph, My Fingerprint, Benchmark,
Manage Words. Profile switcher in the header. Render DB/user data with textContent,
never innerHTML.

## Tests (JUnit, every algorithm), including
- levenshtein("kitten","sitting") == 3
- weighted("test","rest") < weighted("test","best")
- the Soundex/Metaphone case above
- alignment("recieve","receive") gives exactly one ie->ei transposition
- BK-tree results == brute-force results for 200 random misspellings
- reverse("fear of small spaces") has claustrophobia in the top 3

## Docs (update at the END OF EVERY MILESTONE, not just at the end)
README (setup from zero on my OS, one-command run), docs/ARCHITECTURE.md (diagram),
docs/ER.md (Mermaid ER diagram, normalization argument, why each index exists,
EXPLAIN output proving the indexes are used), docs/VIVA.md (every algorithm/structure:
what, why, time/space complexity, a tiny worked example as a table, likely examiner
questions + answers), docs/DEMO.md (a 5-minute demo script for the evaluation).

## How to work with me
1. Check my environment first (OS, java -version, mvn -v, mysql --version,
   git --version). Tell me what's missing and how to install it. Don't write code
   that can't run here.
2. Save this brief as SPEC.md. Create a short CLAUDE.md (stack, run/test commands,
   hard rules, "read SPEC.md before each milestone") that imports @PROGRESS.md, and
   keep PROGRESS.md as a milestone checklist you update as you go.
3. Plan before coding: show me package layout, schema, API endpoints, milestones.
   Wait for my OK.
4. git init. Build in milestones; each ends runnable, tests passing, committed:
   M1  skeleton, schema, JDBC DAOs, CRUD, exact lookup, browse, categories, favorites, basic UI
   M2  seed importer + seed.sql
   M3  Trie prefix search, Levenshtein, BK-tree, basic suggestions
   M4  keyboard-aware weighted distance, Soundex/Metaphone, two-stage ranking
   M5  profiles + Typo Fingerprint
   M6  "Why?" visualizer
   M7  reverse dictionary
   M8  anagrams, rhymes, word graph
   M9  benchmark panel
   M10 polish + final docs pass
   If I run out of time, whatever is finished must still be a complete, demoable app.
5. Before implementing each algorithm, explain it in <=5 lines with a tiny worked
   example (table or diagram).
6. After each milestone, ask me 2-3 viva-style questions about what you just built.
   If I get one wrong, give me a hint first, not the answer.
7. In algorithm code prefer readable loops over clever stream chains. Comment the
   "why", not the "what".
