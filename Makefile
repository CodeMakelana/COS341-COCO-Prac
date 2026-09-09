FILE ?= samples/valid-basic.txt

.PHONY: build run clean

build:
	javac -d out src/lexer/*.java src/Main.java

run: build
	java -cp out Main $(FILE)

clean:
	rm -rf out
