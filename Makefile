FILE ?= samples/valid-basic.txt
COUNT ?= 2000
SEED ?= 1

# java's classpath separator, and the jpackage option that only exists on Windows
ifeq ($(OS),Windows_NT)
    SEP := ;
    WIN_OPTS := --win-console
else
    SEP := :
    WIN_OPTS :=
endif
TEST_CP := "out$(SEP)out-test"

.PHONY: build run test semtest codegentest test-build gen mutate fuzz jar exe clean

build:
	javac --release 17 -d out src/lexer/*.java src/parser/*.java src/tree/*.java src/semantic/*.java src/codegen/*.java src/Main.java

run: build
	java -cp out Main $(FILE)

test: build
	@echo "=== valid-basic.txt ===" > lexer-test-output.txt
	java -cp out Main samples/valid-basic.txt >> lexer-test-output.txt
	@echo "" >> lexer-test-output.txt
	@echo "=== invalid-bad-token.txt ===" >> lexer-test-output.txt
	-java -cp out Main samples/invalid-bad-token.txt >> lexer-test-output.txt # meant to fail (exit 1); the leading - stops make reporting that as an error

# ---- projects 2a + 2b: *_accept* must pass, *_type-err* must get a type error, every other file a semantic error ----

semtest: build
	@fail=0; for f in samples/semantic/*.txt samples/types/*.txt; do 	    out=$$(java -cp out Main "$$f"); code=$$?; 	    case "$$f" in 	        *_accept*) [ $$code -eq 0 ] && ok=1 || ok=0 ;; 	        *_type-err*) [ $$code -ne 0 ] && echo "$$out" | grep -q "Type error\|float-integer-conflict" && ok=1 || ok=0 ;; 	        *) [ $$code -ne 0 ] && echo "$$out" | grep -q "Semantic error" && ok=1 || ok=0 ;; 	    esac; 	    if [ $$ok -eq 1 ]; then echo "PASS $$f"; else echo "FAIL $$f"; echo "$$out"; fail=1; fi; 	done; exit $$fail

# ---- projects 3a + 3b: every samples/codegen program must compile with g++ and print its .out file (needs g++) ----

codegentest: test-build
	sh test/codegen/codegen-test.sh $(SEEDS)

# ---- announcement #23 test tools (test/spltest, not part of the submission) ----

test-build: build
	javac --release 17 -cp out -d out-test test/spltest/*.java

gen: test-build
	java -cp $(TEST_CP) spltest.Fuzz gen -o SPL.txt

mutate: test-build
	java -cp $(TEST_CP) spltest.Fuzz mutate -i SPL.txt -o SPL-bad.txt

fuzz: test-build
	java -cp $(TEST_CP) spltest.Fuzz fuzz --count $(COUNT) --seed $(SEED)

# ---- the executable the tutors run ----

# compiled into a fresh out-jar/, so no class file left over from an older build ends up in the jar
jar:
	rm -rf out-jar && mkdir -p dist/jar
	javac --release 17 -d out-jar src/lexer/*.java src/parser/*.java src/tree/*.java src/semantic/*.java src/codegen/*.java src/Main.java
	jar --create --file dist/jar/group12.jar --main-class Main -C out-jar .
	cp packaging/run.bat packaging/run.sh dist/jar/

exe: jar
	rm -rf out-pkg dist/SPLFrontend
	mkdir -p out-pkg
	cp dist/jar/group12.jar out-pkg/
	jpackage --type app-image --name SPLFrontend --input out-pkg --main-jar group12.jar \
		--main-class Main --arguments SPL.txt --add-modules java.base $(WIN_OPTS) --dest dist

clean:
	rm -rf out out-test out-jar out-pkg dist
