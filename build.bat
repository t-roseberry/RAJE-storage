@echo off
if not exist out mkdir out
javac -Xlint:-options --release 8 -d out src\storage\Status.java src\storage\Storage.java src\app\Main.java src\tests\TestRunner.java
if errorlevel 1 exit /b 1