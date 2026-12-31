package io.github.shreeharinadig.payforge.bank;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The real HTTP client against a tiny fake server, so every kind of failure can be produced. */
class HttpBankGatewayTest {

    private final AtomicInteger calls = new AtomicInteger();
    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private BankResponse chargeAgainst(int status, String body, long delayMillis) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/simulated-bank/charges", exchange -> {
            calls.incrementAndGet();
            try {
                Thread.sleep(delayMillis);
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        server.start();
        return charge(server.getAddress().getPort());
    }

    /** Serves one status code per call, in order, then repeats the last one. */
    private BankResponse statusAgainst(int... statuses) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/simulated-bank/charges", exchange -> {
            int status = statuses[Math.min(calls.getAndIncrement(), statuses.length - 1)];
            byte[] bytes = "{\"status\":\"DECLINED\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, status == 200 ? bytes.length : -1);
            if (status == 200) {
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
        var properties = new BankClientProperties("http",
                "http://localhost:" + server.getAddress().getPort(),
                Duration.ofSeconds(1), Duration.ofSeconds(1));
        return new HttpBankGateway(properties).status(UUID.randomUUID());
    }

    @Test
    void aStatusCheckIsRetriedAfterAServerError() throws IOException {
        assertThat(statusAgainst(500, 500, 200).status()).isEqualTo(BankResponse.Status.DECLINED);
        assertThat(calls).hasValue(3);
    }

    @Test
    void aStatusCheckGivesUpAfterThreeTries() throws IOException {
        assertThat(statusAgainst(500).status()).isEqualTo(BankResponse.Status.UNKNOWN);
        assertThat(calls).hasValue(3);
    }

    @Test
    void noSuchChargeIsNotRetried() throws IOException {
        assertThat(statusAgainst(404).status()).isEqualTo(BankResponse.Status.UNKNOWN);
        assertThat(calls).hasValue(1);
    }

    private static BankResponse charge(int port) {
        var properties = new BankClientProperties("http", "http://localhost:" + port,
                Duration.ofSeconds(1), Duration.ofMillis(300));
        return new HttpBankGateway(properties).charge(new BankChargeRequest(UUID.randomUUID(), 100));
    }

    @Test
    void readsAnApproval() throws IOException {
        BankResponse response = chargeAgainst(200, "{\"status\":\"APPROVED\",\"reference\":\"B-1\"}", 0);

        assertThat(response).isEqualTo(new BankResponse(BankResponse.Status.APPROVED, "B-1"));
    }

    @Test
    void readsADecline() throws IOException {
        assertThat(chargeAgainst(200, "{\"status\":\"DECLINED\"}", 0).status())
                .isEqualTo(BankResponse.Status.DECLINED);
    }

    @Test
    void errorStatusIsUnknownAndNotRetried() throws IOException {
        assertThat(chargeAgainst(500, "", 0).status()).isEqualTo(BankResponse.Status.UNKNOWN);
        assertThat(calls).hasValue(1);
    }

    @Test
    void slowAnswerIsUnknownAndNotRetried() throws IOException {
        BankResponse response = chargeAgainst(200, "{\"status\":\"APPROVED\"}", 900);

        assertThat(response.status()).isEqualTo(BankResponse.Status.UNKNOWN);
        assertThat(calls).hasValue(1);
    }

    @Test
    void unreadableOrEmptyReplyIsUnknown() throws IOException {
        assertThat(chargeAgainst(200, "not json", 0).status()).isEqualTo(BankResponse.Status.UNKNOWN);
        server.stop(0);
        assertThat(chargeAgainst(200, "{}", 0).status()).isEqualTo(BankResponse.Status.UNKNOWN);
        server.stop(0);
        assertThat(chargeAgainst(200, "", 0).status()).isEqualTo(BankResponse.Status.UNKNOWN);
    }

    @Test
    void refusedConnectionIsUnknown() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        assertThat(charge(closedPort).status()).isEqualTo(BankResponse.Status.UNKNOWN);
    }
}
