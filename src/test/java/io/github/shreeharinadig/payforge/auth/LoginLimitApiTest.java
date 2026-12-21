package io.github.shreeharinadig.payforge.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.shreeharinadig.payforge.TestDatabase;
import io.github.shreeharinadig.payforge.admin.AdminService;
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

/** What a client sees. Each test uses its own made-up address, so counts never overlap. */
@SpringBootTest
@AutoConfigureMockMvc
class LoginLimitApiTest {

    private static final String PASSWORD = "correct-horse-1";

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

    private ResultActions login(String url, String address, String email, String password) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password))
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                }));
    }

    private String registerMerchant() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        mvc.perform(post("/api/v1/merchants").contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Shop", "email": "%s", "settlementCurrency": "INR", "password": "%s"}
                """.formatted(email, PASSWORD))).andExpect(status().isCreated());
        return email;
    }

    @Test
    void merchantLoginIsBlockedAfterFiveWrongPasswordsAndSaysHowLongToWait() throws Exception {
        String email = registerMerchant();
        for (int i = 0; i < 5; i++) {
            login("/api/v1/auth/login", "10.1.0.1", email, "wrong-password").andExpect(status().isUnauthorized());
        }

        login("/api/v1/auth/login", "10.1.0.1", email, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("TOO_MANY_ATTEMPTS"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void theRealOwnerOnAnotherAddressCanStillLogIn() throws Exception {
        String email = registerMerchant();
        for (int i = 0; i < 5; i++) {
            login("/api/v1/auth/login", "10.2.0.1", email, "wrong-password");
        }

        login("/api/v1/auth/login", "10.2.0.2", email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void adminLoginIsLimitedToo() throws Exception {
        admins.ensureAdmin("limit-admin@example.com", "admin-password-123");
        for (int i = 0; i < 5; i++) {
            login("/api/v1/admin/auth/login", "10.3.0.1", "limit-admin@example.com", "wrong-password")
                    .andExpect(status().isUnauthorized());
        }

        login("/api/v1/admin/auth/login", "10.3.0.1", "limit-admin@example.com", "admin-password-123")
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void malformedRequestsAreNotCountedAsGuesses() throws Exception {
        String email = registerMerchant();
        for (int i = 0; i < 10; i++) {
            login("/api/v1/auth/login", "10.4.0.1", email, "").andExpect(status().isBadRequest());
        }

        login("/api/v1/auth/login", "10.4.0.1", email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void guessingManyEmailsFromOneAddressIsBlockedWhateverTheEmail() throws Exception {
        String email = registerMerchant();
        for (int i = 0; i < 30; i++) {
            login("/api/v1/auth/login", "10.5.0.1", "nobody" + i + "@example.com", "wrong-password")
                    .andExpect(status().isUnauthorized());
        }

        login("/api/v1/auth/login", "10.5.0.1", email, PASSWORD).andExpect(status().isTooManyRequests());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM merchant", Long.class)).isEqualTo(1);
    }
}
