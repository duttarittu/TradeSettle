package com.tradesettle.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.ObjectMapper;
import com.tradesettle.config.SecurityTestConfig;
import com.tradesettle.dto.ChargeBreakdown;
import com.tradesettle.dto.ChargesPreviewRequest;
import com.tradesettle.dto.ChargesPreviewResponse;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.service.ChargesService;

// See InstrumentControllerTest for why SecurityTestConfig must be imported here.
@WebMvcTest(ChargesController.class)
@Import(SecurityTestConfig.class)
class ChargesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ChargesService chargesService;

    private ChargeBreakdown sampleBreakdown() {
        return new ChargeBreakdown(
                new BigDecimal("150.00"), new BigDecimal("20.00"), new BigDecimal("5.18"),
                new BigDecimal("0.15"), new BigDecimal("22.50"), new BigDecimal("4.56"), new BigDecimal("202.39"));
    }

    @Test
    void preview_buy_returns200WithTotalCost() throws Exception {
        ChargesPreviewRequest request = new ChargesPreviewRequest("INFY", Side.BUY, TradeType.DELIVERY, 100, new BigDecimal("1500.00"));
        ChargesPreviewResponse response = new ChargesPreviewResponse(
                "INFY", Side.BUY, TradeType.DELIVERY, 100, new BigDecimal("1500.00"), new BigDecimal("150000.00"),
                sampleBreakdown(), new BigDecimal("150202.39"), null);
        when(chargesService.preview(eq(request))).thenReturn(response);

        mockMvc.perform(post("/api/charges/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("INFY"))
                .andExpect(jsonPath("$.charges.totalCharges").value(202.39))
                .andExpect(jsonPath("$.totalCost").value(150202.39))
                .andExpect(jsonPath("$.netProceeds").doesNotExist());
    }

    @Test
    void preview_sell_returns200WithNetProceeds() throws Exception {
        ChargesPreviewRequest request = new ChargesPreviewRequest("INFY", Side.SELL, TradeType.DELIVERY, 100, new BigDecimal("1500.00"));
        ChargesPreviewResponse response = new ChargesPreviewResponse(
                "INFY", Side.SELL, TradeType.DELIVERY, 100, new BigDecimal("1500.00"), new BigDecimal("150000.00"),
                sampleBreakdown(), null, new BigDecimal("149797.61"));
        when(chargesService.preview(eq(request))).thenReturn(response);

        mockMvc.perform(post("/api/charges/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.netProceeds").value(149797.61))
                .andExpect(jsonPath("$.totalCost").doesNotExist());
    }

    @Test
    void preview_whenSymbolNotFound_returns404() throws Exception {
        ChargesPreviewRequest request = new ChargesPreviewRequest("MISSING", Side.BUY, TradeType.DELIVERY, 100, new BigDecimal("1500.00"));
        when(chargesService.preview(eq(request)))
                .thenThrow(new ResourceNotFoundException("Instrument with symbol 'MISSING' not found"));

        mockMvc.perform(post("/api/charges/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Instrument with symbol 'MISSING' not found"));
    }

    @Test
    void preview_whenRequestInvalid_returns400() throws Exception {
        String invalidJson = """
                {"symbol": "", "side": null, "tradeType": "DELIVERY", "quantity": -5, "price": 0}
                """;

        mockMvc.perform(post("/api/charges/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());
    }
}
