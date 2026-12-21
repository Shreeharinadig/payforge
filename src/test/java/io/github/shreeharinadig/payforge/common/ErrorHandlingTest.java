package io.github.shreeharinadig.payforge.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.shreeharinadig.payforge.AsAdmin;
import io.github.shreeharinadig.payforge.merchant.Merchant;
import io.github.shreeharinadig.payforge.merchant.MerchantService;
import io.github.shreeharinadig.payforge.order.OrderService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** What the client sees when something goes wrong inside the server. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AsAdmin.class)
class ErrorHandlingTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private OrderService orders;

    @MockitoBean
    private MerchantService merchants;

    @Test
    void anUnexpectedErrorGivesAGenericAnswerWithNoInternalDetail() throws Exception {
        when(orders.get(any())).thenThrow(new IllegalStateException("password=hunter2 table=orders"));

        String body = mvc.perform(get("/api/v1/orders/" + UUID.randomUUID()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("hunter2").doesNotContain("table=orders");
    }

    @Test
    void anOverlappingUpdateIsReportedAsAConflict() throws Exception {
        when(merchants.get(any())).thenThrow(new ObjectOptimisticLockingFailureException(Merchant.class, "x"));

        mvc.perform(get("/api/v1/merchants/" + UUID.randomUUID()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONCURRENT_UPDATE"));
    }
}
