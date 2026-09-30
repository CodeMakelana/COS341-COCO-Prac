@echo off
rem SPL front end: parses SPL.txt (or the file given as argument) and writes tree.xml
if "%~1"=="" (
    java -jar "%~dp0spl-frontend.jar" SPL.txt
) else (
    java -jar "%~dp0spl-frontend.jar" %*
)
