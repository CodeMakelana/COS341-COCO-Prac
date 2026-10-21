#!/bin/sh
# SPL compiler: compiles SPL.txt (or the file given as argument) and writes
# tree.xml, symbol-table.txt and the C++ target code output.cpp
if [ $# -eq 0 ]; then
    set -- SPL.txt
fi
exec java -jar "$(dirname "$0")/spl-frontend.jar" "$@"
