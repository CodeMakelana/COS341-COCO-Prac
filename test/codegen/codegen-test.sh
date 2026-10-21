#!/bin/sh
# code generation test (projects 3a + 3b). run from the repo root after `make test-build`:
#   sh test/codegen/codegen-test.sh [CONDITION_SEEDS]
# needs java and g++, e.g. in WSL or Linux.
#
# 1. every samples/codegen/*.txt is compiled by our front end; its output.cpp must
#    - only use commands of the 3a/3b target code (no else, no != <= >=, no && ||,
#      no C loops), checked with comments and string literals removed,
#    - compile with g++ in strict C++98 (so older/online compilers accept it too),
#    - print exactly the matching *.out file.
# 2. CONDITION_SEEDS (default 20) random programs from spltest.ConditionProgram check
#    that every nested not/and/or in branches and all four loop kinds behaves exactly
#    like the same condition evaluated in Java.

repo=$(pwd)
seeds=${1:-20}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
fails=0
total=0

# $1 = SPL file, $2 = file with the exact expected output
check() {
    total=$((total + 1))
    name=$(basename "$1")
    rm -rf "$work/run" && mkdir "$work/run" && cd "$work/run" || exit 1
    if ! java -cp "$repo/out" Main "$1" > main.log 2>&1; then
        echo "FAIL $name: rejected by the front end"; sed 's/^/     /' main.log | head -4
        fails=$((fails + 1)); cd "$repo"; return
    fi
    banned=$(sed -e 's://.*$::' -e 's:/\*[^*]*\*/::g' -e 's/"[^"]*"//g' output.cpp \
        | grep -nE '(^|[^a-z])(else|while|for|do|switch)([^a-z]|$)|!=|<=|>=|&&|\|\|')
    if [ -n "$banned" ]; then
        echo "FAIL $name: command outside the target language:"; echo "$banned" | head -3 | sed 's/^/     /'
        fails=$((fails + 1)); cd "$repo"; return
    fi
    if ! g++ -std=c++98 -pedantic-errors -o prog output.cpp 2> gcc.log; then
        echo "FAIL $name: g++ rejects the output"; head -3 gcc.log | sed 's/^/     /'
        fails=$((fails + 1)); cd "$repo"; return
    fi
    actual=$(./prog)
    expected=$(cat "$2")
    if [ "$actual" = "$expected" ]; then
        echo "ok   $name"
    else
        echo "FAIL $name: printed '$actual', expected '$expected'"
        fails=$((fails + 1))
    fi
    cd "$repo"
}

for f in "$repo"/samples/codegen/*.txt; do
    check "$f" "${f%.txt}.out"
done

if [ ! -d "$repo/out-test" ]; then
    echo "FAIL: out-test/ is missing, run 'make test-build' first"; exit 1
fi
for seed in $(seq 1 "$seeds"); do
    java -cp "$repo/out:$repo/out-test" spltest.ConditionProgram \
        "$work/random-conditions-seed-$seed.txt" "$work/cond.out" "$seed" || exit 1
    check "$work/random-conditions-seed-$seed.txt" "$work/cond.out"
done

echo "$((total - fails)) of $total passed"
[ "$fails" -eq 0 ]
