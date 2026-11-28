# Lexiprint

A first-year B.Tech CSE Java evaluation project ("Dictionary and Word Suggestion Tool"),
defended in a viva. **Read SPEC.md before starting each milestone.**

@PROGRESS.md

## Stack (fixed; ask before adding anything)
Java (JDK 25 installed, compiled with `--release 17`), Maven, Jakarta Servlets on embedded
Tomcat 11, MySQL 8 via plain JDBC, Gson, JUnit 5. Frontend: plain HTML, hand-written CSS,
vanilla JS (fetch). No frameworks, CSS libraries or chart libraries.

## Commands (valid from M1)
- Run: `mvn compile exec:java`, then open http://localhost:8080
- Test: `mvn test` (algorithm tests only, no MySQL needed)
- Seed importer (M2): `mvn compile exec:java -Dexec.mainClass=com.lexiprint.seed.SeedImporter`
- Reset DB: run `db/schema.sql` then `db/seed.sql` (Workbench "Run SQL Script", or
  `cmd /c "mysql -u root -p --default-character-set=utf8mb4 < db\schema.sql"`)

## Hard rules
- Every algorithm and data structure is hand-written Java. Libraries are plumbing only.
  JS fetches and renders. No algorithm logic runs in the browser.
- The code must be readable and defensible by a first-year student: plain classes, readable
  loops instead of stream chains, comments that explain why.
- The BK-tree uses plain integer Levenshtein only, because it needs a true metric.
- Use PreparedStatement and try-with-resources for every query. No ORM.
- Render DB and user data with textContent, never innerHTML.
- Credentials live only in config.properties (gitignored). config.example.properties is committed.
- Before implementing an algorithm, explain it in at most 5 lines with a tiny worked example.
- Every milestone ends runnable, with tests passing, docs updated (README, docs/*),
  PROGRESS.md ticked and a commit. Then ask 2-3 viva questions, giving a hint before the answer.
