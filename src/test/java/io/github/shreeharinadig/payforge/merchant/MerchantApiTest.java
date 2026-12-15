package io.github.shreeharinadig.payforge.merchant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.shreeharinadig.payforge.TestDatabase;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Sends requests through Spring MVC, the service and the repository. MockMvc does this
 * without a real server. Needs the PostgreSQL container; each test starts with empty tables.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AsAdmin.class)
class MerchantApiTest {

    private static final String URL = "/api/v1/merchants";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        TestDatabase.empty(jdbc);
    }

    private static String uniqueEmail() {
        return "m-" + UUID.randomUUID() + "@example.com";
    }

    private static String body(String name, String email, String currency) {
        return """
                {"name": "%s", "email": "%s", "settlementCurrency": "%s", "password": "test-password-1"}
                """.formatted(name, email, currency);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String createMerchant(String name, String email) throws Exception {
        String response = send(post(URL), body(name, email, "INR"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.data.id");
    }

    @Test
    void createsAMerchantAndTellsWhereItIs() throws Exception {
        String email = uniqueEmail();

        send(post(URL), body("  Chai Corner  ", email.toUpperCase(), "INR"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.data.name").value("Chai Corner"))
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.createdAt").isString())
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(jsonPath("$.error").value((Object) null));
    }

    @Test
    void locationHeaderPointsToTheNewMerchant() throws Exception {
        var result = send(post(URL), body("Location Shop", uniqueEmail(), "INR")).andReturn();
        String id = JsonPath.read(result.getResponse().getContentAsString(), "$.data.id");

        assertThat(result.getResponse().getHeader("Location"))
                .endsWith(URL + "/" + id);
    }

    @Test
    void getsOneMerchant() throws Exception {
        String id = createMerchant("Book Nook", uniqueEmail());

        mvc.perform(get(URL + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id));
    }

    @Test
    void listsAndFiltersByNameIgnoringCase() throws Exception {
        createMerchant("Zebra Zone", uniqueEmail());
        createMerchant("Other Store", uniqueEmail());

        mvc.perform(get(URL).param("name", "zEBRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[*].name", contains("Zebra Zone")));
    }

    @Test
    void reportsEveryInvalidField() throws Exception {
        send(post(URL), body("  a  ", "not-an-email", "XYZ"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.fields[*].field",
                        contains("email", "name", "settlementCurrency")));
    }

    @Test
    void requiresAllFieldsOnCreate() throws Exception {
        send(post(URL), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.fields", hasSize(4)));
    }

    @Test
    void rejectsADuplicateEmailEvenWithDifferentCase() throws Exception {
        String email = uniqueEmail();
        createMerchant("First Shop", email);

        send(post(URL), body("Second Shop", email.toUpperCase(), "INR"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_RESOURCE"));
    }

    @Test
    void putReplacesAllDetails() throws Exception {
        String id = createMerchant("Old Name", uniqueEmail());
        String newEmail = uniqueEmail();

        send(put(URL + "/" + id), body("New Name", newEmail, "USD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("New Name"))
                .andExpect(jsonPath("$.data.email").value(newEmail))
                .andExpect(jsonPath("$.data.settlementCurrency").value("USD"));
    }

    @Test
    void putRejectsAMissingField() throws Exception {
        String id = createMerchant("Whole Shop", uniqueEmail());

        send(put(URL + "/" + id), """
                {"name": "Only A Name"}
                """)
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchChangesOnlyTheFieldsSent() throws Exception {
        String email = uniqueEmail();
        String id = createMerchant("Patch Shop", email);

        send(patch(URL + "/" + id), """
                {"name": "Patched Shop"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Patched Shop"))
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.settlementCurrency").value("INR"));
    }

    @Test
    void patchRejectsBlankValues() throws Exception {
        String id = createMerchant("Strict Shop", uniqueEmail());

        send(patch(URL + "/" + id), """
                {"name": "   ", "email": ""}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.fields[*].field", contains("email", "name")));
    }

    @Test
    void updateCannotTakeAnotherMerchantsEmail() throws Exception {
        String taken = uniqueEmail();
        createMerchant("Owner Shop", taken);
        String id = createMerchant("Copy Shop", uniqueEmail());

        send(patch(URL + "/" + id), "{\"email\": \"" + taken + "\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void deletesAMerchantAndFreesTheEmail() throws Exception {
        String email = uniqueEmail();
        String id = createMerchant("Short Lived", email);

        mvc.perform(delete(URL + "/" + id))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mvc.perform(get(URL + "/" + id)).andExpect(status().isNotFound());
        createMerchant("Replacement", email);
    }

    @Test
    void returnsNotFoundForAnUnknownMerchant() throws Exception {
        String missing = URL + "/" + UUID.randomUUID();

        mvc.perform(get(missing))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        send(put(missing), body("Ghost", uniqueEmail(), "INR")).andExpect(status().isNotFound());
        send(patch(missing), "{}").andExpect(status().isNotFound());
        mvc.perform(delete(missing)).andExpect(status().isNotFound());
    }

    @Test
    void frameworkErrorsUseTheSameShape() throws Exception {
        send(post(URL), "{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("BAD_REQUEST"));
        mvc.perform(get(URL + "/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("BAD_REQUEST"));
        mvc.perform(delete(URL))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
        mvc.perform(get("/api/v1/nothing-here"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    @Test
    void healthEndpointIsNotWrapped() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }
}
