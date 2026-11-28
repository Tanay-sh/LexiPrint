# 5-minute demo

## Before you present
1. Reset the data, so that rehearsal clicks do not change the results:
   `.\run.cmd "-Dexec.mainClass=com.lexiprint.tools.InitDb"`
2. Start the app with `.\run.cmd` and open http://localhost:8080. Start it **after** step 1,
   because the app reads the words into memory when it starts.
3. On a projector, use Windows light mode (the page follows the system theme) and zoom to 125%.
4. Have a terminal ready for `mvn test`. If `mvn` is not on your PATH, use the full path shown in `run.cmd`.

Set the profile box to **(none)** to begin. Stored words work offline. Fetching a new meaning and the Listen button need internet.
To be safe, search your demo words once while online: they are then saved.

## 0:00 Dictionary basics (1 min)
- Type `cl` and show the autocomplete (**Trie**). In **Browse A-Z**, type `th` in "Words starting with..." (live Trie prefix search); searching `wh` also lists its prefix matches. Search `ReCeIvE`: exact lookup ignores case (**HashMap**).
- **Browse A-Z**, then change the sort menu (**TreeMap** range, **Comparator** chains, hand-written **merge sort**).
- **Categories**: parts of speech come from the meanings table, and each row shows that kind of meaning; custom ones are many-to-many.
- **Manage words**: add a word, search it, delete it. MySQL and every in-memory index update together.

## 1:00 "Did you mean?" (1.5 min)
| Type | Top result | What it shows |
|---|---|---|
| `recieve` | receive | a swap costs only 0.4 |
| `teh` | the | the swap check: plain Levenshtein calls this 2 edits, beyond radius 1 |
| `claustrofobia` | claustrophobia | 2 edits, and it also sounds the same |
| `perspacaious` | perspicacious | click it: the meaning is fetched live and saved |

Read one score line aloud: each mistake has a cost, and sounding alike subtracts 0.3.

Two stages: **recall** (BK-tree with plain Levenshtein + neighbour swaps + same Metaphone code +
your past choices), then **rank** (weighted distance - bonuses; ties go to the more common word).

## 2:30 Sounds-like (45 s)
**Word Lab** opens on `fonetik` and `phonetic`: Soundex F532 and P532 (miss, because it keeps the
first letter); Metaphone FNTK for both (match).

## 3:15 Typo Fingerprint, the main feature (1.25 min)
1. Search `wierd` with no profile: **weird** and **wired** tie.
2. Pick **Asha**: weird is first. Open **My Fingerprint**: Asha swaps ie and ei.
3. Pick **Ben**, search `wierd` again: **wired** is first. Same typo, different answer.
4. Teach it live: press **+ New**. Search `fier` and click **fire**; search `hier` and click **hire**.
   Search `wierd`: **wired** is now first. Show the habits table: cost 0.40 became 0.20.

Formula: `base x max(0.25, 1 / (1 + 0.5 x count))`. All numbers are in `algo/Costs.java`.

## 4:30 Proof (30 s)
Run `mvn test`. Point out: test→rest costs less than test→best; the BK-tree gives the same results as
brute force on 200 random misspellings; the demo profile counts match their typo history.

## Likely questions (short answers)
- **Why not use the weighted distance in the BK-tree?** The tree skips branches using the triangle
  inequality. Weighted, personal costs are not a metric, so real matches could be silently lost.
- **How does a BK-tree delete?** It only marks the word, because removing a node would orphan its children.
  When more than 10% are marked, it rebuilds.
- **Why learn from the non-personal alignment?** So that cheaper learned costs cannot decide what gets
  learned next (no feedback loop).
- **Why is `rest` closer to `test` than `best`?** r and t touch on the keyboard, so that substitution costs 0.5.
- **Thread safety?** A ReadWriteLock: many readers, or one writer. The database is written first.
- **SQL injection?** Every query with user input uses PreparedStatement `?` marks.
- **Normalisation?** 3NF. `confusion_stats` is a deliberate summary of `typo_log`, kept for speed.
- **Limits?** About 173,000 spellings, but a meaning needs internet the first time. With so many
  spellings, rare words can outrank a common one that has a worse score (searching `fonetik` now
  lists phonetic third; show Metaphone in Word Lab instead).
  Definitions come from Wiktionary, the phonetic rules are simplified English, and profiles have no security.

## Future scope (not built)
- Animated "Why this suggestion?" view of the DP table
- Reverse dictionary (describe a word, get the word: inverted index + TF-IDF)
- Anagrams and spelling-based rhymes
- Synonym/antonym word graph with a BFS "connect two words" finder
- Benchmark page (BK-tree vs brute force, Trie vs TreeMap vs SQL LIKE)
- 26x26 typo heatmap, and a larger vocabulary
