# Lexiprint

A dictionary that learns how you misspell. Java servlets on embedded Tomcat, MySQL via plain JDBC,
hand-written algorithms, plain HTML/CSS/JS.

## Setup (Windows, once)
1. Need: JDK 17 or newer, Maven, MySQL 8 running.
2. In MySQL Workbench, connected as root, open `db/setup_user.sql` and run it.
3. `copy config.example.properties config.properties` (change the password in both files if you like).
4. Create the tables and load the words:
   `mvn compile exec:java "-Dexec.mainClass=com.lexiprint.tools.InitDb"`

Without `mvn` on your PATH, use `run.cmd` (it calls the Maven bundled with IntelliJ). For step 4:
`.\run.cmd "-Dexec.mainClass=com.lexiprint.tools.InitDb"`

The Maven download cache is `D:/m2repo` (see `.mvn/maven.config`).

## Run
`.\run.cmd` (or `mvn compile exec:java`), then open http://localhost:8080. Stop with Ctrl+C.

## Test
`mvn test` (no MySQL needed).

## Seed data
`db/seed.sql` is committed, so the app works fully offline (only the optional audio button needs internet).
It was built once by the importer, which caches API answers in `data/cache`:
`mvn compile exec:java "-Dexec.mainClass=com.lexiprint.seed.SeedImporter"`

## All English words
At startup, `data/enable1.txt` (about 173,000 spellings) is loaded into the Trie and BK-tree only.
Searching one that MySQL lacks fetches its meaning from the Free Dictionary API (3-second limit) and
saves it, so it works offline afterwards.

## Data sources and licences
- Spellings (`data/enable1.txt`): the ENABLE word list (Alan Beale and others), released into the public
  domain. Copy taken from https://github.com/dolph/dictionary. Filtered with `data/blocked_stems.txt`.
- Word list and frequency ranks (`data/ngsl_1.2_stats.csv`): New General Service List 1.2 by
  Browne, C., Culligan, B. and Phillips, J., [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/),
  from https://www.newgeneralservicelist.com
- Definitions: [Free Dictionary API](https://dictionaryapi.dev); the text comes from Wiktionary contributors, CC BY-SA.
- Pronunciation audio: linked from Wikimedia Commons; each file has its own licence, shown under the word.
- The share-alike licences cover this data (including `db/seed.sql`), not the Java code.
- Showcase words also have hand-written definitions (`data/showcase_words.txt`).

Re-running step 4 resets everything, including profiles and favorites.
The demo profiles have no passwords: this is a demo feature, not security.
