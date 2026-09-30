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

.PHONY: build run test test-build gen mutate fuzz jar exe clean

build:
	javac --release 17 -d out src/lexer/*.java src/parser/*.java src/tree/*.java src/Main.java

run: build
	java -cp out Main $(FILE)

test: build
	@echo "=== valid-basic.txt ===" > lexer-test-output.txt
	java -cp out Main samples/valid-basic.txt >> lexer-test-output.txt
	@echo "" >> lexer-test-output.txt
	@echo "=== invalid-bad-token.txt ===" >> lexer-test-output.txt
	java -cp out Main samples/invalid-bad-token.txt >> lexer-test-output.txt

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

jar: build
	mkdir -p dist/jar
	jar --create --file dist/jar/spl-frontend.jar --main-class Main -C out .
	cp packaging/run.bat packaging/run.sh dist/jar/

exe: jar
	rm -rf out-pkg dist/SPLFrontend
	mkdir -p out-pkg
	cp dist/jar/spl-frontend.jar out-pkg/
	jpackage --type app-image --name SPLFrontend --input out-pkg --main-jar spl-frontend.jar \
		--main-class Main --arguments SPL.txt --add-modules java.base $(WIN_OPTS) --dest dist

clean:
	rm -rf out out-test out-pkg dist
