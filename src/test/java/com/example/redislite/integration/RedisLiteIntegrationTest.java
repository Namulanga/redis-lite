package com.example.redislite.integration;

import com.example.redislite.server.KVServer;
import org.junit.jupiter.api.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class RedisLiteIntegrationTest {

    private static final int PORT = 16379;
    private static Thread serverThread;

    @BeforeAll
    static void startServer() throws InterruptedException {
        KVServer server = new KVServer(PORT);
        serverThread = new Thread(server::start);
        serverThread.setDaemon(true);
        serverThread.start();
        Thread.sleep(300);
    }

    private static class TestClient implements AutoCloseable {
        private final Socket socket;
        private final PrintWriter out;
        private final BufferedReader in;

        TestClient() throws IOException {
            this.socket = new Socket("localhost", PORT);
            this.out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            String greeting = in.readLine();
            assertEquals("OK Connected to Redis Lite", greeting);
        }

        String send(String command) throws IOException {
            out.println(command);
            return in.readLine();
        }

        @Override
        public void close() throws IOException {
            out.println("QUIT");
            in.readLine();
            socket.close();
        }
    }

    @Test
    @DisplayName("Сценарий 1: Базовый CRUD-цикл (SET -> GET -> UPDATE -> DEL -> GET)")
    void scenario1_BasicCrudLifecycle() throws IOException {
        try (TestClient client = new TestClient()) {
            assertEquals("OK", client.send("SET user:1 Ivan"));
            assertEquals("Ivan", client.send("GET user:1"));

            assertEquals("OK", client.send("SET user:1 Petr"));
            assertEquals("Petr", client.send("GET user:1"));

            String delResp = client.send("DEL user:1");
            assertTrue(delResp.equals("1") || delResp.equals("OK") || delResp.equals("DELETED"));

            assertEquals("ERROR Key not found", client.send("GET user:1"));
        }
    }

    @Test
    @DisplayName("Сценарий 2: Успешная транзакция (BEGIN -> операции -> COMMIT)")
    void scenario2_SuccessfulTransaction() throws IOException {
        try (TestClient client = new TestClient()) {
            assertEquals("OK", client.send("BEGIN"));
            assertEquals("OK", client.send("SET item:1 Laptop"));
            assertEquals("OK", client.send("SET item:2 Mouse"));
            assertEquals("OK", client.send("COMMIT"));

            assertEquals("Laptop", client.send("GET item:1"));
            assertEquals("Mouse", client.send("GET item:2"));
        }
    }

    @Test
    @DisplayName("Сценарий 3: Откат транзакции при ошибке внутри блока BEGIN..COMMIT")
    void scenario3_TransactionRollbackOnCommandError() throws IOException {
        try (TestClient client = new TestClient()) {
            assertEquals("OK", client.send("SET account 100"));

            assertEquals("OK", client.send("BEGIN"));
            assertEquals("OK", client.send("SET account 500"));

            String errResp = client.send("UNKNOWN_CMD test");
            assertTrue(errResp.startsWith("ERROR"));

            String commitResp = client.send("COMMIT");
            assertEquals("ERROR Transaction aborted", commitResp);

            assertEquals("100", client.send("GET account"));
        }
    }

    @Test
    @DisplayName("Сценарий 4: Сохранение данных между разными клиентскими сессиями и обработка ошибок")
    void scenario4_PersistenceAcrossSessionsAndErrorHandling() throws IOException {
        try (TestClient client1 = new TestClient()) {
            assertEquals("OK", client1.send("SET shared_key hello"));

            String err1 = client1.send("COMMIT");
            assertTrue(err1.startsWith("ERROR"));
        }

        try (TestClient client2 = new TestClient()) {
            assertEquals("hello", client2.send("GET shared_key"));
        }
    }
}
