#!/bin/sh
# SPL front end: parses SPL.txt (or the file given as argument) and writes tree.xml
if [ $# -eq 0 ]; then
    set -- SPL.txt
fi
exec java -jar "$(dirname "$0")/spl-frontend.jar" "$@"
