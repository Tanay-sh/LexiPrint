@echo off
rem Starts the app. Uses the Maven bundled with IntelliJ (change the path if yours differs).
cd /d "%~dp0"
call "C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" compile exec:java %*
