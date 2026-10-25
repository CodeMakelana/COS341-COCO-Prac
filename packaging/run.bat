@echo off
rem SPL compiler: compiles SPL.txt (or the file given as argument) and writes
rem tree.xml, symbol-table.txt and the C++ target code output.cpp
if "%~1"=="" (
    java -jar "%~dp0group12.jar" SPL.txt
) else (
    java -jar "%~dp0group12.jar" %*
)
