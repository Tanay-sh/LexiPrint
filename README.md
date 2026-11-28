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

Re-running step 4 resets everything, including profiles and favorites.
The demo profiles have no passwords: this is a demo feature, not security.
