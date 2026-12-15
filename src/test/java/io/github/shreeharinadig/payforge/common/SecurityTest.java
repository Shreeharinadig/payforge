package io.github.shreeharinadig.payforge.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.shreeharinadig.payforge.TestDatabase;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Login, tokens and rule R8, using real tokens from the login endpoint. */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityTest {

    private static final String PASSWORD = "correct-horse-1";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtEncoder encoder;

    @BeforeEach
    void emptyTables() {
        TestDatabase.empty(jdbc);
    }

    private record Shop(String id, String email, String token) {
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String json)
            throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request.header("Idempotency-Key", UUID.randomUUID().toString()));
    }

    private static String read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    private ResultActions register(String email, String password) throws Exception {
        return send(post("/api/v1/merchants"), null, """
                {"name": "Shop", "email": "%s", "settlementCurrency": "INR", "password": "%s"}
                """.formatted(email, password));
    }

    private ResultActions login(String email, String password) throws Exception {
        return send(post("/api/v1/auth/login"), null,
                "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password));
    }

    private Shop newShop() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        String id = read(register(email, PASSWORD).andExpect(status().isCreated()), "$.data.id");
        String token = read(login(email, PASSWORD).andExpect(status().isOk()), "$.data.accessToken");
        return new Shop(id, email, token);
    }

    private static String orderJson(String merchantId) {
        return "{\"merchantId\": \"%s\", \"amountMinor\": 1000, \"currency\": \"INR\"}"
                .formatted(merchantId);
    }

    @Test
    void passwordIsStoredOnlyAsABcryptHashAndNeverReturned() throws Exception {
        String body = register("a@example.com", PASSWORD).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain(PASSWORD).doesNotContain("password");
        assertThat(jdbc.queryForObject("SELECT password_hash FROM merchant_credential", String.class))
                .startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    void shortPasswordIsRejectedAndNothingIsSaved() throws Exception {
        register("b@example.com", "short").andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM merchant", Long.class)).isZero();
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        Shop shop = newShop();

        for (ResultActions attempt : new ResultActions[] {
                login(shop.email(), "wrong-password"), login("nobody@example.com", PASSWORD)}) {
            attempt.andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("BAD_CREDENTIALS"));
        }
    }

    @Test
    void requestsWithoutAValidTokenAreRefused() throws Exception {
        Shop shop = newShop();
        String url = "/api/v1/merchants/" + shop.id();

        send(get(url), null, null).andExpect(status().isUnauthorized())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        send(get(url), "not-a-token", null).andExpect(status().isUnauthorized());
        send(get("/api/v1/orders"), null, null).andExpect(status().isUnauthorized());
        send(get("/api/v1/payments"), null, null).andExpect(status().isUnauthorized());

        // Change the signed content: the signature no longer matches.
        String[] parts = shop.token().split("\\.");
        String forged = parts[0] + "." + parts[1].substring(1) + "." + parts[2];
        send(get(url), forged, null).andExpect(status().isUnauthorized());

        // Correctly signed but expired.
        Instant past = Instant.now().minusSeconds(3600);
        String expired = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("payforge").subject(shop.id())
                        .issuedAt(past.minusSeconds(60)).expiresAt(past).build())).getTokenValue();
        send(get(url), expired, null).andExpect(status().isUnauthorized());
    }

    @Test
    void merchantsCannotListEveryoneOrSeeMetrics() throws Exception {
        Shop shop = newShop();
        send(get("/api/v1/merchants"), shop.token(), null).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        send(get("/actuator/metrics"), shop.token(), null).andExpect(status().isForbidden());
        send(get("/actuator/health"), null, null).andExpect(status().isOk());
    }

    @Test
    void aMerchantCannotReadOrChangeAnotherMerchant() throws Exception {
        Shop mine = newShop();
        Shop other = newShop();
        String url = "/api/v1/merchants/" + other.id();

        send(get(url), mine.token(), null).andExpect(status().isNotFound());
        send(patch(url), mine.token(), "{\"name\": \"Hacked\"}").andExpect(status().isNotFound());
        send(delete(url), mine.token(), null).andExpect(status().isNotFound());
        send(get(url), other.token(), null).andExpect(jsonPath("$.data.name").value("Shop"));
    }

    @Test
    void ordersPaymentsAndRefundsArePrivateToTheirMerchant() throws Exception {
        Shop owner = newShop();
        Shop thief = newShop();
        String order = read(send(post("/api/v1/orders"), owner.token(), orderJson(owner.id()))
                .andExpect(status().isCreated()), "$.data.id");
        String payUrl = "/api/v1/orders/" + order + "/payments";

        send(post("/api/v1/orders"), thief.token(), orderJson(owner.id()))
                .andExpect(status().isNotFound());
        send(get("/api/v1/orders/" + order), thief.token(), null).andExpect(status().isNotFound());
        send(post(payUrl), thief.token(), "{\"method\": \"CARD\"}").andExpect(status().isNotFound());

        String payment = read(send(post(payUrl), owner.token(), "{\"method\": \"CARD\"}")
                .andExpect(status().isCreated()), "$.data.id");
        send(get("/api/v1/payments/" + payment), thief.token(), null)
                .andExpect(status().isNotFound());
        send(post("/api/v1/payments/" + payment + "/refunds"), thief.token(),
                "{\"amountMinor\": 100}").andExpect(status().isNotFound());

        for (String list : new String[] {
                "/api/v1/orders", "/api/v1/orders?merchantId=" + owner.id(),
                "/api/v1/payments", "/api/v1/payments?orderId=" + order}) {
            send(get(list), thief.token(), null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items", hasSize(0)));
        }
        send(get("/api/v1/orders"), owner.token(), null)
                .andExpect(jsonPath("$.data.items", hasSize(1)));
        send(get("/api/v1/payments"), owner.token(), null)
                .andExpect(jsonPath("$.data.items", hasSize(1)));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refund", Long.class)).isZero();
    }
}
