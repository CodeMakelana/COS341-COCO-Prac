FILE ?= samples/valid-basic.txt

.PHONY: build run test clean

build:
	javac -d out src/lexer/*.java src/parser/*.java src/tree/*.java src/Main.java

run: build
	java -cp out Main $(FILE)

test: build
	@echo "=== valid-basic.txt ===" > lexer-test-output.txt
	java -cp out Main samples/valid-basic.txt >> lexer-test-output.txt
	@echo "" >> lexer-test-output.txt
	@echo "=== invalid-bad-token.txt ===" >> lexer-test-output.txt
	java -cp out Main samples/invalid-bad-token.txt >> lexer-test-output.txt

clean:
	rm -rf out
