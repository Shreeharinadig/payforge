package io.github.shreeharinadig.payforge.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.shreeharinadig.payforge.TestDatabase;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The admin role, with real tokens from the two login endpoints. */
@SpringBootTest
@AutoConfigureMockMvc
class AdminTest {

    private static final String ADMIN_PASSWORD = "admin-password-123";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AdminService admins;

    @BeforeEach
    void emptyTables() {
        TestDatabase.empty(jdbc);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String json)
            throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    private static String read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    private static String credentials(String email, String password) {
        return "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password);
    }

    private String adminToken() throws Exception {
        admins.ensureAdmin("root@example.com", ADMIN_PASSWORD);
        return read(send(post("/api/v1/admin/auth/login"), null,
                credentials("root@example.com", ADMIN_PASSWORD)).andExpect(status().isOk()),
                "$.data.accessToken");
    }

    private String registerMerchant() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        String id = read(send(post("/api/v1/merchants"), null, """
                {"name": "Shop", "email": "%s", "settlementCurrency": "INR", "password": "merchant-pass-1"}
                """.formatted(email)).andExpect(status().isCreated()), "$.data.id");
        return id + "|" + read(send(post("/api/v1/auth/login"), null,
                credentials(email, "merchant-pass-1")).andExpect(status().isOk()),
                "$.data.accessToken");
    }

    @Test
    void adminCanLogInAndStoredPasswordIsAHash() throws Exception {
        adminToken();

        assertThat(jdbc.queryForObject("SELECT password_hash FROM admin_account", String.class))
                .startsWith("$2").doesNotContain(ADMIN_PASSWORD);
    }

    @Test
    void wrongPasswordUnknownEmailAndMerchantCredentialsAreAllRefused() throws Exception {
        adminToken();
        registerMerchant();
        String merchantEmail = jdbc.queryForObject("SELECT email FROM merchant", String.class);

        for (String body : new String[] {
                credentials("root@example.com", "wrong-password-1"),
                credentials("nobody@example.com", ADMIN_PASSWORD),
                credentials(merchantEmail, "merchant-pass-1")}) {
            send(post("/api/v1/admin/auth/login"), null, body).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("BAD_CREDENTIALS"));
        }
    }

    @Test
    void adminCanListMerchantsAndSeeAnyMerchantsData() throws Exception {
        String admin = adminToken();
        String[] shop = registerMerchant().split("\\|");
        String order = read(send(post("/api/v1/orders"), shop[1], """
                {"merchantId": "%s", "amountMinor": 1000, "currency": "INR"}
                """.formatted(shop[0])).andExpect(status().isCreated()), "$.data.id");

        send(get("/api/v1/merchants"), admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)));
        send(get("/api/v1/merchants/" + shop[0]), admin, null).andExpect(status().isOk());
        send(get("/api/v1/orders/" + order), admin, null).andExpect(status().isOk());
        send(get("/api/v1/orders"), admin, null).andExpect(jsonPath("$.data.items", hasSize(1)));
    }

    @Test
    void aMerchantTokenStillCannotDoAdminThings() throws Exception {
        String merchantToken = registerMerchant().split("\\|")[1];

        send(get("/api/v1/merchants"), merchantToken, null).andExpect(status().isForbidden());
    }

    @Test
    void adminAccountCannotBeCreatedThroughTheApi() throws Exception {
        send(post("/api/v1/admin"), null, credentials("x@example.com", ADMIN_PASSWORD))
                .andExpect(status().isUnauthorized());
        send(post("/api/v1/merchants"), null, """
                {"name": "Shop", "email": "m@example.com", "settlementCurrency": "INR",
                 "password": "merchant-pass-1", "role": "ADMIN"}
                """).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_account", Long.class)).isZero();
    }

    @Test
    void startupCreatesTheAdminOnceAndNeverReplacesAnExistingOne() {
        assertThat(admins.ensureAdmin("Root@Example.com", ADMIN_PASSWORD)).isTrue();
        String firstHash = jdbc.queryForObject("SELECT password_hash FROM admin_account", String.class);

        assertThat(admins.ensureAdmin("root@example.com", "a-different-password")).isFalse();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_account", Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM admin_account", String.class))
                .isEqualTo(firstHash);
    }

    @Test
    void weakPasswordOrMissingEmailStopsStartup() {
        assertThatThrownBy(() -> admins.ensureAdmin("root@example.com", "short"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> admins.ensureAdmin(" ", ADMIN_PASSWORD))
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_account", Long.class)).isZero();
    }
}
