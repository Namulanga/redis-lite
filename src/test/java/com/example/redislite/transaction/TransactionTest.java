package com.example.redislite.transaction;

import com.example.redislite.store.KeyValueStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TransactionTest {

    private Transaction transaction;
    private KeyValueStore store;

    @BeforeEach
    void setUp() {
        transaction = new Transaction();
        store = new KeyValueStore();
    }

    // --- Тесты set() и getValue() (6 кейсов) ---

    @ParameterizedTest
    @CsvSource({
            "key1, val1",
            "user:1, Anna",
            "empty, ''",
            "spaceKey, 'hello world'",
            "num, 12345"
    })
    @DisplayName("set & getValue: сохранение изменений в буфере транзакции")
    void shouldStoreSetChangesInBuffer(String key, String value) {
        transaction.set(key, value);

        assertTrue(transaction.hasChange(key));
        assertEquals(Optional.of(value), transaction.getValue(key));
    }

    @Test
    @DisplayName("set & getValue: перезапись значения по тому же ключу внутри транзакции")
    void shouldOverwriteValueInTransaction() {
        transaction.set("name", "Anna");
        transaction.set("name", "Maria");

        assertEquals(Optional.of("Maria"), transaction.getValue("name"));
    }

    // --- Тесты delete() и hasChange() (5 кейсов) ---

    @Test
    @DisplayName("delete & hasChange: регистрация удаления ключа как Optional.empty()")
    void shouldRecordDeleteAsEmptyOptional() {
        assertFalse(transaction.hasChange("k1"));

        transaction.delete("k1");
        assertTrue(transaction.hasChange("k1"));
        assertEquals(Optional.empty(), transaction.getValue("k1"));
    }

    @Test
    @DisplayName("delete после set по одному ключу оставляет в буфере удаление")
    void shouldReplaceSetWithDelete() {
        transaction.set("temp", "123");
        transaction.delete("temp");

        assertTrue(transaction.hasChange("temp"));
        assertEquals(Optional.empty(), transaction.getValue("temp"));
    }

    @Test
    @DisplayName("set после delete по одному ключу восстанавливает новое значение")
    void shouldReplaceDeleteWithSet() {
        transaction.delete("temp");
        transaction.set("temp", "restored");

        assertTrue(transaction.hasChange("temp"));
        assertEquals(Optional.of("restored"), transaction.getValue("temp"));
    }

    @Test
    @DisplayName("getValue для нетронутого ключа возвращает null")
    void shouldReturnNullForUntouchedKey() {
        assertFalse(transaction.hasChange("untouched"));
        assertNull(transaction.getValue("untouched"));
    }

    // --- Тесты markFailed() и isFailed() (5 кейсов) ---

    @Test
    @DisplayName("markFailed & isFailed: переключение флага ошибки транзакции")
    void shouldTrackFailedState() {
        assertFalse(transaction.isFailed());

        transaction.markFailed();
        assertTrue(transaction.isFailed());

        // Повторный вызов оставляет true
        transaction.markFailed();
        assertTrue(transaction.isFailed());
    }

    // --- Тесты applyTo() (5 кейсов) ---

    @Test
    @DisplayName("applyTo: применение добавления, обновления и удаления к KeyValueStore")
    void shouldApplyAllChangesToStore() {
        store.set("existing", "old");
        store.set("toDelete", "bye");

        transaction.set("newKey", "hello");
        transaction.set("existing", "updated");
        transaction.delete("toDelete");

        // До applyTo изменения в store не попали
        assertEquals("old", store.get("existing").orElse(null));
        assertTrue(store.containsKey("toDelete"));
        assertFalse(store.containsKey("newKey"));

        // Применяем транзакцию
        transaction.applyTo(store);

        assertEquals("hello", store.get("newKey").orElse(null));
        assertEquals("updated", store.get("existing").orElse(null));
        assertFalse(store.containsKey("toDelete"));
    }

    @Test
    @DisplayName("applyTo: пустая транзакция не меняет содержимое store")
    void shouldDoNothingOnEmptyTransaction() {
        store.set("k1", "v1");
        transaction.applyTo(store);

        assertEquals(1, store.size());
        assertEquals("v1", store.get("k1").orElse(null));
    }
}
