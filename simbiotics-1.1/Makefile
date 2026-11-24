JAVAC = javac
BIN = bin
SRC = $(shell find src -name *.java)
CLS = $(patsubst src/%.java, bin/%.class, $(SRC))

SPACE =
SPACE +=
JARS = $(wildcard jars/*.jar)
CLASSPATH = $(subst $(SPACE),:,$(JARS))


all: setup build

setup:
	@mkdir -p $(BIN)

build:
	@$(JAVAC) -d $(BIN) -classpath $(CLASSPATH) -sourcepath src $(SRC)
	@echo "Manifest-Version: 1.0" > manifest.txt
	@echo "Main-Class: simbiotics.loader.Loader" >> manifest.txt
	@echo "Class-Path: $(JARS)" >> manifest.txt
	@echo "" >> manifest.txt

	jar cmf manifest.txt simbiotics.jar jars -C $(BIN) simbiotics -C $(BIN) cx3dp

clean:
	rm -rf $(BIN)
	rm manifest.txt
