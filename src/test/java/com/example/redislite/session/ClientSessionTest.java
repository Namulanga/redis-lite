package com.example.redislite.session;

import com.example.redislite.store.KeyValueStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ClientSessionTest {

    private KeyValueStore store;
    private ClientSession session;

    @BeforeEach
    void setUp() {
        store = new KeyValueStore();
        session = new ClientSession(store);
    }

    // --- Тесты set() и get() вне транзакции и внутри транзакции (6 кейсов) ---

    @ParameterizedTest
    @CsvSource({
            "k1, v1",
            "user, Anna",
            "empty, ''",
            "msg, 'Hello World'"
    })
    @DisplayName("set & get: работа вне транзакции сохраняет данные сразу в store")
    void shouldSetAndGetDirectlyWithoutTransaction(String key, String value) {
        session.set(key, value);

        assertEquals(Optional.of(value), session.get(key));
        assertEquals(Optional.of(value), store.get(key));
    }

    @Test
    @DisplayName("set & get: чтение собственных незафиксированных изменений внутри транзакции")
    void shouldReadOwnUncommittedWritesInsideTransaction() {
        store.set("balance", "100");

        session.begin();
        session.set("balance", "500");
        session.set("newKey", "temp");

        // Сессия видит новые значения
        assertEquals(Optional.of("500"), session.get("balance"));
        assertEquals(Optional.of("temp"), session.get("newKey"));

        // В store всё ещё старые данные
        assertEquals(Optional.of("100"), store.get("balance"));
        assertTrue(store.get("newKey").isEmpty());
    }

    // --- Тесты delete() (5 кейсов) ---

    @Test
    @DisplayName("delete: удаление существующего и несуществующего ключа вне транзакции")
    void shouldDeleteWithoutTransaction() {
        assertFalse(session.delete("missing"));

        session.set("temp", "123");
        assertTrue(session.delete("temp"));
        assertTrue(session.get("temp").isEmpty());
        assertFalse(store.containsKey("temp"));
        assertFalse(session.delete("temp"));
    }

    @Test
    @DisplayName("delete: удаление ключа внутри транзакции скрывает его до commit")
    void shouldDeleteInsideTransaction() {
        store.set("item", "book");

        session.begin();
        assertTrue(session.delete("item"));
        assertTrue(session.get("item").isEmpty());
        assertFalse(session.delete("item")); // повторное удаление внутри той же транзакции -> false

        // В основном хранилище ключ жив до commit
        assertTrue(store.containsKey("item"));

        assertEquals("OK", session.commit());
        assertFalse(store.containsKey("item"));
    }

    // --- Тесты begin(), isInTransaction(), commit() и markTransactionFailed() (6 кейсов) ---

    @Test
    @DisplayName("begin & isInTransaction: переключение флага активной транзакции")
    void shouldTrackTransactionState() {
        assertFalse(session.isInTransaction());

        session.begin();
        assertTrue(session.isInTransaction());

        session.commit();
        assertFalse(session.isInTransaction());
    }

    @Test
    @DisplayName("begin: повторный вызов begin внутри активной транзакции вызывает IllegalArgumentException")
    void shouldThrowWhenTransactionAlreadyStarted() {
        session.begin();
        assertThrows(IllegalArgumentException.class, () -> session.begin());
    }

    @Test
    @DisplayName("commit: вызов commit без активной транзакции вызывает IllegalArgumentException")
    void shouldThrowWhenCommitWithoutActiveTransaction() {
        assertThrows(IllegalArgumentException.class, () -> session.commit());
    }

    @Test
    @DisplayName("commit: успешная фиксация изменений в основном хранилище")
    void shouldCommitChangesToStore() {
        session.begin();
        session.set("city", "Moscow");
        String result = session.commit();

        assertEquals("OK", result);
        assertFalse(session.isInTransaction());
        assertEquals("Moscow", store.get("city").orElse(null));
    }

    @Test
    @DisplayName("markTransactionFailed & commit: отмена транзакции при ошибке без записи в store")
    void shouldAbortFailedTransactionOnCommit() {
        store.set("x", "10");

        session.begin();
        session.set("x", "999");
        session.set("y", "new");
        session.markTransactionFailed();

        String result = session.commit();

        assertEquals("ERROR Transaction aborted", result);
        assertFalse(session.isInTransaction());
        assertEquals("10", store.get("x").orElse(null));
        assertTrue(store.get("y").isEmpty());
    }

    @Test
    @DisplayName("markTransactionFailed: вызов вне транзакции не вызывает ошибок")
    void shouldIgnoreMarkFailedOutsideTransaction() {
        assertDoesNotThrow(() -> session.markTransactionFailed());
        assertFalse(session.isInTransaction());
    }
}
