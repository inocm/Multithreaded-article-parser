SRC_DIR := .
MAIN_CLASS := Tema1
LIBS := ../libraries/*
ARGS ?=

# Toate fișierele sursă
SOURCES := $(shell find $(SRC_DIR) -name "*.java")

# Regula build compilează toate fișierele
build:
	javac -cp "$(LIBS):." $(SOURCES)

# Rulare
run: build
	java -cp ".:$(LIBS)" $(MAIN_CLASS) $(ARGS)

# Șterge toate fișierele .class din folderul curent
clean:
	find $(SRC_DIR) -name "*.class" -delete
