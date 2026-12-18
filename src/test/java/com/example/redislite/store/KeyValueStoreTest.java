package com.example.redislite.store;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class KeyValueStoreTest {

    private KeyValueStore store;

    @BeforeEach
    void setUp() {
        store = new KeyValueStore();
    }

    // --- Тесты метода set() (7 кейсов) ---

    @ParameterizedTest
    @CsvSource({
            "name, Anna",
            "city, Tallinn",
            "emptyVal, ''",
            "spacesKey, 'value with spaces'",
            "special!@#$, '!@#$%^&*()'",
            "numericKey, 1234567890"
    })
    @DisplayName("set: сохранение различных пар ключ-значение")
    void testSetVariousValues(String key, String value) {
        store.set(key, value);
        assertEquals(Optional.of(value), store.get(key));
    }

    @Test
    @DisplayName("set: перезапись существующего значения без увеличения size")
    void testSetOverwriteExistingKey() {
        store.set("name", "Anna");
        store.set("name", "Maria");

        assertEquals("Maria", store.get("name").orElse(null));
        assertEquals(1, store.size());
    }

    // --- Тесты метода get() (6 кейсов) ---

    @Test
    @DisplayName("get: получение существующего ключа возвращает заполненный Optional")
    void testGetExistingKey() {
        store.set("lang", "Java");
        Optional<String> result = store.get("lang");

        assertTrue(result.isPresent());
        assertEquals("Java", result.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown", "NAME", "name ", "", "non_existent"})
    @DisplayName("get: получение несуществующего ключа возвращает Optional.empty()")
    void testGetMissingKeys(String missingKey) {
        store.set("name", "Anna");
        assertTrue(store.get(missingKey).isEmpty());
    }

    // --- Тесты метода delete() (7 кейсов) ---

    @Test
    @DisplayName("delete: удаление существующего ключа возвращает true")
    void testDeleteExistingKey() {
        store.set("name", "Anna");

        assertTrue(store.delete("name"));
        assertFalse(store.containsKey("name"));
        assertEquals(0, store.size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown", "NAME", "", "missing_1", "123"})
    @DisplayName("delete: удаление несуществующего ключа возвращает false")
    void testDeleteMissingKeys(String missingKey) {
        store.set("name", "Anna");
        assertFalse(store.delete(missingKey));
    }

    @Test
    @DisplayName("delete: повторное удаление уже удаленного ключа возвращает false")
    void testDeleteTwice() {
        store.set("temp", "123");
        assertTrue(store.delete("temp"));
        assertFalse(store.delete("temp"));
    }

    // --- Тесты метода containsKey() (5 кейсов) ---

    @Test
    @DisplayName("containsKey: проверка наличия существующих и удаленных ключей")
    void testContainsKey() {
        assertFalse(store.containsKey("k1"));

        store.set("k1", "v1");
        store.set("k2", "v2");
        assertTrue(store.containsKey("k1"));
        assertTrue(store.containsKey("k2"));
        assertFalse(store.containsKey("K1"));

        store.delete("k1");
        assertFalse(store.containsKey("k1"));
    }

    // --- Тесты методов clear() и size() (5 кейсов) ---

    @Test
    @DisplayName("clear и size: подсчет элементов и полная очистка хранилища")
    void testClearAndSize() {
        assertEquals(0, store.size());

        store.set("name", "Anna");
        store.set("city", "Tallinn");
        store.set("role", "Admin");
        assertEquals(3, store.size());

        store.clear();
        assertEquals(0, store.size());
        assertTrue(store.get("name").isEmpty());

        // Повторный clear на пустом хранилище не вызывает ошибок
        assertDoesNotThrow(() -> store.clear());
        assertEquals(0, store.size());
    }
}
