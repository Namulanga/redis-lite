package com.example.redislite.command;

import com.example.redislite.session.ClientSession;
import com.example.redislite.store.KeyValueStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class CommandFactoryTest {

    private CommandFactory factory;
    private KeyValueStore store;
    private ClientSession session;

    @BeforeEach
    void setUp() {
        factory = new CommandFactory();
        store = new KeyValueStore();
        session = new ClientSession(store);
    }

    // --- Тесты CommandFactory.getCommand() (7 кейсов) ---

    @ParameterizedTest
    @CsvSource({
            "GET, com.example.redislite.command.impl.GetCommand",
            "SET, com.example.redislite.command.impl.SetCommand",
            "DEL, com.example.redislite.command.impl.DelCommand",
            "BEGIN, com.example.redislite.command.impl.BeginCommand",
            "COMMIT, com.example.redislite.command.impl.CommitCommand",
            "get, com.example.redislite.command.impl.GetCommand",
            "sEt, com.example.redislite.command.impl.SetCommand"
    })
    @DisplayName("getCommand: получение всех зарегистрированных команд независимо от регистра")
    void shouldReturnCorrectCommandInstance(String name, String expectedClassName) throws ClassNotFoundException {
        Command command = factory.getCommand(name);
        assertNotNull(command);
        assertEquals(Class.forName(expectedClassName), command.getClass());
    }

    @ParameterizedTest
    @ValueSource(strings = {"UNKNOWN", "PUT", "REMOVE", "ROLLBACK", "", "   ", "123"})
    @DisplayName("getCommand: неизвестная команда вызывает IllegalArgumentException")
    void shouldThrowOnUnknownCommand(String invalidName) {
        assertThrows(IllegalArgumentException.class, () -> factory.getCommand(invalidName));
    }

    // --- Тесты SetCommand.execute() (6 кейсов) ---

    @Test
    @DisplayName("SetCommand: сохранение и обновление значения")
    void shouldExecuteSetCommand() {
        Command setCmd = factory.getCommand("SET");

        assertEquals("OK", setCmd.execute(session, new String[]{"SET", "user", "Anna"}));
        assertEquals("Anna", store.get("user").orElse(null));

        assertEquals("OK", setCmd.execute(session, new String[]{"SET", "user", "Maria"}));
        assertEquals("Maria", store.get("user").orElse(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SET", "SET onlyKey"})
    @DisplayName("SetCommand: ошибка при нехватке аргументов")
    void shouldRejectInvalidSetArgs(String raw) {
        Command setCmd = factory.getCommand("SET");
        String[] args = raw.split(" ");
        assertThrows(IllegalArgumentException.class, () -> setCmd.execute(session, args));
    }

    // --- Тесты GetCommand.execute() (5 кейсов) ---

    @Test
    @DisplayName("GetCommand: чтение существующего ключа и ошибка при отсутствии")
    void shouldExecuteGetCommand() {
        Command setCmd = factory.getCommand("SET");
        Command getCmd = factory.getCommand("GET");

        setCmd.execute(session, new String[]{"SET", "city", "Moscow"});
        assertEquals("Moscow", getCmd.execute(session, new String[]{"GET", "city"}));

        assertThrows(IllegalArgumentException.class,
                () -> getCmd.execute(session, new String[]{"GET", "unknown"}));
    }

    @Test
    @DisplayName("GetCommand: ошибка при неверном числе аргументов")
    void shouldRejectInvalidGetArgs() {
        Command getCmd = factory.getCommand("GET");
        assertThrows(IllegalArgumentException.class, () -> getCmd.execute(session, new String[]{"GET"}));
        assertThrows(IllegalArgumentException.class, () -> getCmd.execute(session, new String[]{"GET", "a", "b"}));
    }

    // --- Тесты DelCommand.execute() (5 кейсов) ---

    @Test
    @DisplayName("DelCommand: удаление существующего ключа и ошибка при повторном удалении")
    void shouldExecuteDelCommand() {
        Command setCmd = factory.getCommand("SET");
        Command delCmd = factory.getCommand("DEL");

        setCmd.execute(session, new String[]{"SET", "temp", "val"});
        String res1 = delCmd.execute(session, new String[]{"DEL", "temp"});
        assertTrue(res1.equals("1") || res1.equals("OK") || res1.equals("DELETED"));

        assertThrows(IllegalArgumentException.class,
                () -> delCmd.execute(session, new String[]{"DEL", "temp"}));
    }

    @Test
    @DisplayName("DelCommand: ошибка при неверном числе аргументов")
    void shouldRejectInvalidDelArgs() {
        Command delCmd = factory.getCommand("DEL");
        assertThrows(IllegalArgumentException.class, () -> delCmd.execute(session, new String[]{"DEL"}));
        assertThrows(IllegalArgumentException.class, () -> delCmd.execute(session, new String[]{"DEL", "k1", "k2"}));
    }

    // --- Тесты BeginCommand и CommitCommand (5 кейсов) ---

    @Test
    @DisplayName("BeginCommand и CommitCommand: транзакционное выполнение команд")
    void shouldExecuteBeginAndCommit() {
        Command beginCmd = factory.getCommand("BEGIN");
        Command setCmd = factory.getCommand("SET");
        Command commitCmd = factory.getCommand("COMMIT");

        assertEquals("OK", beginCmd.execute(session, new String[]{"BEGIN"}));
        assertEquals("OK", setCmd.execute(session, new String[]{"SET", "tx_key", "tx_val"}));

        assertTrue(store.get("tx_key").isEmpty());

        assertEquals("OK", commitCmd.execute(session, new String[]{"COMMIT"}));
        assertEquals("tx_val", store.get("tx_key").orElse(null));
    }
}
