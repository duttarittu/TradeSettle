package com.tradesettle.exception;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.core.TypeInformation;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.tradesettle.config.SecurityTestConfig;
import com.tradesettle.controller.ChargesController;
import com.tradesettle.controller.InstrumentController;
import com.tradesettle.controller.SettlementController;
import com.tradesettle.controller.TradeController;
import com.tradesettle.entity.Trade;
import com.tradesettle.service.ChargesService;
import com.tradesettle.service.InstrumentService;
import com.tradesettle.service.SettlementService;
import com.tradesettle.service.TradeService;

// Each case here is Spring's own exception, not ours - triggered by real MockMvc
// dispatch wherever that's possible (type mismatch, missing param, malformed
// JSON, unmapped URL), and by stubbing the mocked service only where the real
// trigger needs infrastructure a @WebMvcTest slice doesn't load (a real
// repository, for the sort-property case).
// SecurityTestConfig must be imported: see InstrumentControllerTest for why.
@WebMvcTest(controllers = {InstrumentController.class, TradeController.class, ChargesController.class, SettlementController.class})
@Import(SecurityTestConfig.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InstrumentService instrumentService;
    @MockitoBean
    private TradeService tradeService;
    @MockitoBean
    private ChargesService chargesService;
    @MockitoBean
    private SettlementService settlementService;

    @Test
    @WithMockUser
    void invalidSortProperty_returns400() throws Exception {
        when(instrumentService.list(any())).thenThrow(
                new PropertyReferenceException("bogusField", TypeInformation.of(Trade.class), List.of()));

        mockMvc.perform(get("/api/instruments").param("sort", "bogusField,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void malformedJsonBody_returns400() throws Exception {
        mockMvc.perform(post("/api/charges/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"symbol\": \"INFY\", "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void unknownEnumValueInBody_returns400() throws Exception {
        String json = """
                {"symbol": "INFY", "side": "NOT_A_SIDE", "tradeType": "DELIVERY", "quantity": 10, "price": 100.00}
                """;

        mockMvc.perform(post("/api/charges/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser
    void wrongTypeInPathVariable_returns400() throws Exception {
        mockMvc.perform(get("/api/trades/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid value 'not-a-number' for parameter 'id'"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void wrongTypeInRequestParam_returns400() throws Exception {
        mockMvc.perform(post("/api/settlement/run").param("date", "2026-01-15").param("mode", "NOT_A_MODE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void missingRequiredRequestParam_returns400() throws Exception {
        mockMvc.perform(get("/api/settlement/obligations"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void unmappedUrl_returns404() throws Exception {
        mockMvc.perform(get("/api/this-does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
