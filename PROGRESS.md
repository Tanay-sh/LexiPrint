# Progress

Status: M1-M5 (lite) done and committed on 2026-11-28; demo script in docs/DEMO.md. Waiting on the student to run db/setup_user.sql on their MySQL.

- [x] M0  Environment check, SPEC.md, CLAUDE.md, PROGRESS.md
- [x] M0  Plan approved, git init (IntelliJ Maven, cache D:/m2repo)
- [x] M1  Skeleton, schema, JDBC DAOs, CRUD, exact lookup, browse, categories, favorites, basic UI
- [x] M2  Seed importer + seed.sql (lite: 300 words)
- [x] M3  Trie prefix search, Levenshtein, BK-tree, basic suggestions
- [x] M4  Keyboard-aware weighted distance, Soundex/Metaphone, two-stage ranking
- [x] M5  Typo Fingerprint (lite: habits table, no heatmap)
- [ ] (future scope) M6  "Why?" visualizer
- [ ] (future scope) M7  Reverse dictionary
- [ ] (future scope) M8  Anagrams, rhymes, word graph
- [ ] (future scope) M9  Benchmark panel
- [ ] (future scope) M10 Polish + final docs pass

## Environment (checked 2026-11-27)
- Windows 11 Home; JDK 25.0.3 Temurin on PATH (JAVA_HOME unset); Git 2.54
- Maven: not on PATH, but IntelliJ bundles 3.9.16 (works with JDK 25): `C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd`
- Disk: C: has ~70 MB free (D: 133 GB). Maven cache goes on D: (`MAVEN_ARGS=-Dmaven.repo.local=D:\m2`) until C: is cleaned
- Connector/J 9.7.0 (26.x supports MySQL 8.4+ only); API limit 450 req/5 min/IP, import ~65 min
- MySQL Server 8.0.46 running (service MySQL80); mysql.exe not on PATH; Workbench 8.0 CE installed
- api.dictionaryapi.dev reachable (sends x-ratelimit-limit: 450)
