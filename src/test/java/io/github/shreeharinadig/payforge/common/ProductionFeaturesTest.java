package io.github.shreeharinadig.payforge.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.shreeharinadig.payforge.TestDatabase;
import java.sql.Timestamp;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import io.github.shreeharinadig.payforge.AsAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Auditing, request ids, Actuator and the OpenAPI description. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AsAdmin.class)
class ProductionFeaturesTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        TestDatabase.empty(jdbc);
    }

    private Timestamp column(String name, UUID id) {
        return jdbc.queryForObject(
                "SELECT " + name + " FROM merchant WHERE id = ?", Timestamp.class, id);
    }

    @Test
    void updatedAtMovesOnChangeAndCreatedAtDoesNot() throws Exception {
        String body = mvc.perform(post("/api/v1/merchants").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Audit", "email": "audit@example.com", "settlementCurrency": "INR", "password": "test-password-1"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(body, "$.data.id"));
        Timestamp created = column("created_at", id);
        Timestamp firstUpdate = column("updated_at", id);

        Thread.sleep(20);
        mvc.perform(patch("/api/v1/merchants/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Audit 2\"}")).andExpect(status().isOk());

        assertThat(column("created_at", id)).isEqualTo(created);
        assertThat(column("updated_at", id)).isAfter(firstUpdate);
    }

    @Test
    void everyReplyCarriesARequestIdAndUnsafeOnesAreReplaced() throws Exception {
        mvc.perform(get("/api/v1/merchants")).andExpect(header().exists("X-Request-Id"));
        mvc.perform(get("/api/v1/merchants").header("X-Request-Id", "abc-123"))
                .andExpect(header().string("X-Request-Id", "abc-123"));

        String returned = mvc.perform(get("/api/v1/merchants").header("X-Request-Id", "bad id\nfake"))
                .andReturn().getResponse().getHeader("X-Request-Id");
        assertThat(returned).doesNotContain("bad").doesNotContain("\n");
    }

    @Test
    void actuatorExposesHealthAndInfoButNotMoreByDefault() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/info")).andExpect(jsonPath("$.app.name").value("PayForge"));
        mvc.perform(get("/actuator/metrics")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
    }

    @Test
    void openApiListsThePublicEndpointsAndHidesTheFakeBank() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("PayForge API"))
                .andExpect(jsonPath("$.paths['/api/v1/orders/{orderId}/payments'].post").exists())
                .andExpect(jsonPath("$.paths['/simulated-bank/charges']").doesNotExist());
    }
}
