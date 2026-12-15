package io.github.shreeharinadig.payforge.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.shreeharinadig.payforge.TestDatabase;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import io.github.shreeharinadig.payforge.AsAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AsAdmin.class)
class OrderApiTest {

    private static final String URL = "/api/v1/orders";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        TestDatabase.empty(jdbc);
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String idFrom(ResultActions result) throws Exception {
        String response = result.andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.data.id");
    }

    private String createMerchant() throws Exception {
        return idFrom(postJson("/api/v1/merchants", """
                {"name": "Order Shop", "email": "%s@example.com", "settlementCurrency": "INR", "password": "test-password-1"}
                """.formatted(UUID.randomUUID())));
    }

    private static String orderJson(String merchantId, String amountMinor) {
        return """
                {"merchantId": "%s", "amountMinor": %s, "currency": "INR", "receipt": "R-1"}
                """.formatted(merchantId, amountMinor);
    }

    private String createOrder(String merchantId, long amountMinor) throws Exception {
        return idFrom(postJson(URL, orderJson(merchantId, Long.toString(amountMinor))));
    }

    @Test
    void createsAnOrderAndReadsItBackUnchanged() throws Exception {
        String merchantId = createMerchant();

        var result = postJson(URL, orderJson(merchantId, "49900"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.data.status").value("CREATED"))
                .andExpect(jsonPath("$.data.amountMinor").value(49900))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(result, "$.data.id");
        String createdAt = JsonPath.read(result, "$.data.createdAt");

        mvc.perform(get(URL + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.merchantId").value(merchantId))
                .andExpect(jsonPath("$.data.receipt").value("R-1"))
                .andExpect(jsonPath("$.data.createdAt").value(createdAt));
    }

    @Test
    void rejectsMissingAndNonPositiveValues() throws Exception {
        postJson(URL, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.fields[*].field",
                        contains("amountMinor", "currency", "merchantId")));
        String merchantId = createMerchant();
        postJson(URL, orderJson(merchantId, "0")).andExpect(status().isBadRequest());
        postJson(URL, orderJson(merchantId, "-5")).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsAFractionalAmountInsteadOfCuttingIt() throws Exception {
        postJson(URL, orderJson(createMerchant(), "10.5")).andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM orders", Integer.class)).isZero();
    }

    @Test
    void returnsNotFoundForAnUnknownMerchantOrOrder() throws Exception {
        postJson(URL, orderJson(UUID.randomUUID().toString(), "100")).andExpect(status().isNotFound());
        mvc.perform(get(URL + "/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void pagesThroughOrdersNewestFirstWithoutRepeats() throws Exception {
        String merchantId = createMerchant();
        createOrder(merchantId, 100);
        createOrder(merchantId, 200);
        createOrder(merchantId, 300);

        List<Integer> seen = new ArrayList<>();
        for (int page = 0; page < 2; page++) {
            String response = mvc.perform(get(URL).param("size", "2").param("page", "" + page))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.totalItems").value(3))
                    .andExpect(jsonPath("$.data.totalPages").value(2))
                    .andReturn().getResponse().getContentAsString();
            seen.addAll(JsonPath.read(response, "$.data.items[*].amountMinor"));
        }

        assertThat(seen).containsExactly(300, 200, 100);
    }

    @Test
    void filtersByMerchantAndStatus() throws Exception {
        String mine = createMerchant();
        String other = createMerchant();
        createOrder(mine, 100);
        createOrder(other, 200);

        mvc.perform(get(URL).param("merchantId", mine).param("status", "CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].amountMinor").value(100));
        mvc.perform(get(URL)).andExpect(jsonPath("$.data.items", hasSize(2)));
    }

    @Test
    void rejectsBadListParameters() throws Exception {
        for (String[] bad : new String[][] {
                {"size", "0"}, {"size", "101"}, {"page", "-1"}, {"status", "BOGUS"}}) {
            mvc.perform(get(URL).param(bad[0], bad[1])).andExpect(status().isBadRequest());
        }
    }

    @Test
    void aMerchantWithOrdersCannotBeDeleted() throws Exception {
        String merchantId = createMerchant();
        createOrder(merchantId, 100);

        mvc.perform(delete("/api/v1/merchants/" + merchantId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_IN_USE"));
        mvc.perform(get("/api/v1/merchants/" + merchantId)).andExpect(status().isOk());
    }

    @Test
    void theDatabaseItselfRefusesANonPositiveAmount() throws Exception {
        UUID merchantId = UUID.fromString(createMerchant());

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO orders (id, merchant_id, amount_minor, currency, status, created_at, version)
                VALUES (?, ?, 0, 'INR', 'CREATED', now(), 0)
                """, UUID.randomUUID(), merchantId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void searchTreatsPercentAsOrdinaryText() throws Exception {
        createMerchant();

        mvc.perform(get("/api/v1/merchants").param("name", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }
}
