package com.example.redislite.parser;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class CommandParserTest {

    private final CommandParser parser = new CommandParser();

    @Test
    @DisplayName("parse: разбор команды GET с одним аргументом")
    void shouldParseGetCommand() {
        String[] result = parser.parse("GET name");
        assertArrayEquals(new String[]{"GET", "name"}, result);
    }

    @Test
    @DisplayName("parse: разбор команды SET со значением из нескольких слов")
    void shouldParseSetWithSpacesInValue() {
        String[] result = parser.parse("SET message Hello World");
        assertArrayEquals(new String[]{"SET", "message", "Hello World"}, result);
    }

    @Test
    @DisplayName("parse: приведение имени команды к верхнему регистру")
    void shouldParseCommandCaseInsensitive() {
        assertArrayEquals(new String[]{"GET", "name"}, parser.parse("get name"));
        assertArrayEquals(new String[]{"SET", "k", "v"}, parser.parse("sEt k v"));
        assertArrayEquals(new String[]{"DEL", "k"}, parser.parse("dEl k"));
    }

    @Test
    @DisplayName("parse: разбор команд без аргументов (BEGIN, COMMIT)")
    void shouldParseSingleWordCommands() {
        assertArrayEquals(new String[]{"BEGIN"}, parser.parse("begin"));
        assertArrayEquals(new String[]{"COMMIT"}, parser.parse("COMMIT"));
    }

    @Test
    @DisplayName("parse: сохранение пробелов внутри значения при разборе SET")
    void shouldTrimExtraSpaces() {
        String[] result = parser.parse("   SET    key1    some value   ");
        assertArrayEquals(new String[]{"SET", "key1", "   some value   "}, result);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t", "\n"})
    @DisplayName("parse: отклонение пустой строки, пробелов и null")
    void shouldRejectEmptyOrBlankCommand(String invalidInput) {
        assertThrows(IllegalArgumentException.class, () -> parser.parse(invalidInput));
    }

    @Test
    @DisplayName("parse: разбор команды DEL")
    void shouldParseDelCommand() {
        String[] result = parser.parse("DEL user:42");
        assertArrayEquals(new String[]{"DEL", "user:42"}, result);
    }
}
