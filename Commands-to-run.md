## To run the invalid file, use the following command:

- `make run FILE=samples/invalid-bad-token.txt`

## Testing scope analysis (project 2a)

`make semtest` runs every file in `samples/semantic/`. Files with `_accept` in the name must pass; every other file must be rejected with a `Semantic error`. On success the program also writes `symbol-table.txt` next to `tree.xml`.

## Testing code generation (projects 3a + 3b)

`make codegentest` (or `sh test/codegen/codegen-test.sh` after `make test-build`) needs `java` and `g++`, so run it in WSL or Linux. For every program in `samples/codegen/` it checks that `output.cpp`

- uses only commands of the target code (no `else`, no `!=` `<=` `>=`, no `&&` `||`, no C loops),
- compiles with `g++ -std=c++98 -pedantic-errors`, so older and online compilers accept it too,
- prints exactly the matching `.out` file.

It then runs 20 random programs from `test/spltest/ConditionProgram.java` that check nested `not`/`and`/`or` in branches and all four loop kinds against the same conditions evaluated in Java (`SEEDS=100` for more). To add a case, put `Cnn_name.txt` and the exact output it must print in `Cnn_name.out` into `samples/codegen/`.

## Testing the front end (announcement #23)

The test tools live in `test/spltest/` and are not part of the submitted executable.

| make | what it does |
| --- | --- |
| `make gen` | writes a random, syntactically valid program to `SPL.txt` |
| `make mutate` | copies `SPL.txt` to `SPL-bad.txt` with ONE syntax flaw, says where it put it, and prints the error our parser gives |
| `make fuzz` | 2000 random programs: each must parse to the right tree, and 3 flawed copies of each must be rejected (`COUNT=` / `SEED=` to change) |

Failing programs are saved in `fuzz-failures/`. For hand-made flaws, run `make gen`, edit `SPL.txt` yourself, then `make run FILE=SPL.txt`.

## Building the executable for the tutors

| make | output |
| --- | --- |
| `make jar` | `dist/jar/`: `spl-frontend.jar` + `run.bat` / `run.sh`. Runs on any OS with Java 17+ |
| `make exe` | `dist/SPLFrontend/SPLFrontend.exe` with its own Java inside. Windows only, no Java needed |

Both read `SPL.txt` from the current folder when given no argument, and write `tree.xml`, `symbol-table.txt` and the C++ code `output.cpp` there. Compile the C++ with `g++ output.cpp -o prog`, then run `./prog` (`prog.exe` on Windows).
Upload the **whole** `dist/SPLFrontend` folder (zipped): the exe needs `app/` and `runtime/` next to it.

## Without make (e.g. PowerShell on Windows)

```powershell
# compile (Java 17 class files, so older Java installs can run them)
javac --release 17 -d out src/lexer/*.java src/parser/*.java src/tree/*.java src/semantic/*.java src/codegen/*.java src/Main.java
javac --release 17 -cp out -d out-test test/spltest/*.java

# test tools  (on Linux/macOS the classpath separator is ':' instead of ';')
java -cp "out;out-test" spltest.Fuzz gen -o SPL.txt
java -cp "out;out-test" spltest.Fuzz mutate -i SPL.txt -o SPL-bad.txt
java -cp "out;out-test" spltest.Fuzz fuzz --count 2000 --seed 1

# jar + launchers (compiled into a fresh out-jar, so no stale class file from an older build gets in)
if (Test-Path out-jar) { Remove-Item -Recurse -Force out-jar }
New-Item -ItemType Directory -Force dist/jar, out-pkg
javac --release 17 -d out-jar src/lexer/*.java src/parser/*.java src/tree/*.java src/semantic/*.java src/codegen/*.java src/Main.java
jar --create --file dist/jar/spl-frontend.jar --main-class Main -C out-jar .
Copy-Item packaging/run.bat, packaging/run.sh dist/jar/

# Windows exe (delete dist/SPLFrontend first if it exists)
Copy-Item dist/jar/spl-frontend.jar out-pkg/
jpackage --type app-image --name SPLFrontend --input out-pkg --main-jar spl-frontend.jar --main-class Main --arguments SPL.txt --add-modules java.base --win-console --dest dist
```

`--win-console` matters: without it the exe opens no console and every message, including syntax errors, is lost.
