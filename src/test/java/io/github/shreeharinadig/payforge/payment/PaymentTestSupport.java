package io.github.shreeharinadig.payforge.payment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.shreeharinadig.payforge.TestDatabase;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import io.github.shreeharinadig.payforge.AsAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Shared helpers: every payment test starts with empty tables and builds data through the API. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AsAdmin.class)
abstract class PaymentTestSupport {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        TestDatabase.empty(jdbc);
    }

    protected static String key() {
        return UUID.randomUUID().toString();
    }

    protected ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected static String idFrom(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.id");
    }

    protected String createMerchant() throws Exception {
        return idFrom(postJson("/api/v1/merchants", """
                {"name": "Pay Shop", "email": "%s@example.com", "settlementCurrency": "INR", "password": "test-password-1"}
                """.formatted(UUID.randomUUID())));
    }

    protected String createOrder(String merchantId, long amountMinor) throws Exception {
        return idFrom(postJson("/api/v1/orders", """
                {"merchantId": "%s", "amountMinor": %d, "currency": "INR", "receipt": "R-1"}
                """.formatted(merchantId, amountMinor)));
    }

    protected String createOrder(long amountMinor) throws Exception {
        return createOrder(createMerchant(), amountMinor);
    }

    protected ResultActions pay(String orderId, String idempotencyKey) throws Exception {
        var req = post("/api/v1/orders/" + orderId + "/payments")
                .contentType(MediaType.APPLICATION_JSON).content("{\"method\": \"CARD\"}");
        if (idempotencyKey != null) {
            req = req.header("Idempotency-Key", idempotencyKey);
        }
        return mvc.perform(req);
    }

    /** Creates an order and pays it successfully. Returns the payment id. */
    protected String capturedPayment(long amountMinor) throws Exception {
        return idFrom(pay(createOrder(amountMinor), key()));
    }

    protected ResultActions refund(String paymentId, long amountMinor, String idempotencyKey)
            throws Exception {
        var req = post("/api/v1/payments/" + paymentId + "/refunds")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinor\": " + amountMinor + "}");
        if (idempotencyKey != null) {
            req = req.header("Idempotency-Key", idempotencyKey);
        }
        return mvc.perform(req);
    }

    protected long count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
    }
}
