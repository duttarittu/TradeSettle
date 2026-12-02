package com.tradesettle.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.tradesettle.config.SecurityTestConfig;
import com.tradesettle.dto.ClientObligationResponse;
import com.tradesettle.dto.SettlementRunResponse;
import com.tradesettle.entity.SettlementMode;
import com.tradesettle.entity.SettlementStatus;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.exception.SettlementAlreadyRunException;
import com.tradesettle.service.SettlementService;

// See InstrumentControllerTest for why SecurityTestConfig must be imported here.
// Every /api/settlement/** endpoint is ADMIN-only, hence the class-level
// @WithMockUser - every test in this class needs it, with the same role.
@WebMvcTest(SettlementController.class)
@Import(SecurityTestConfig.class)
@WithMockUser(roles = "ADMIN")
class SettlementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SettlementService settlementService;

    private SettlementRunResponse sampleRun(LocalDate date) {
        return new SettlementRunResponse(1L, date, SettlementStatus.COMPLETED, SettlementMode.PARALLEL,
                10, 9, 1, Instant.parse("2026-01-15T18:00:00Z"), Instant.parse("2026-01-15T18:00:02Z"), 2000L);
    }

    @Test
    void run_whenSuccessful_returns200WithSummary() throws Exception {
        LocalDate date = LocalDate.of(2026, 1, 15);
        when(settlementService.runSettlement(eq(date), eq(SettlementMode.PARALLEL))).thenReturn(sampleRun(date));

        mockMvc.perform(post("/api/settlement/run").param("date", "2026-01-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.mode").value("PARALLEL"))
                .andExpect(jsonPath("$.settledTrades").value(9))
                .andExpect(jsonPath("$.failedTrades").value(1));
    }

    @Test
    void run_whenModeExplicitlySequential_passesModeThrough() throws Exception {
        LocalDate date = LocalDate.of(2026, 1, 16);
        when(settlementService.runSettlement(eq(date), eq(SettlementMode.SEQUENTIAL)))
                .thenReturn(sampleRun(date));

        mockMvc.perform(post("/api/settlement/run").param("date", "2026-01-16").param("mode", "SEQUENTIAL"))
                .andExpect(status().isOk());
    }

    @Test
    void run_whenDateAlreadySettled_returns409() throws Exception {
        LocalDate date = LocalDate.of(2026, 1, 15);
        when(settlementService.runSettlement(eq(date), eq(SettlementMode.PARALLEL)))
                .thenThrow(new SettlementAlreadyRunException("Settlement for " + date + " has already been run"));

        mockMvc.perform(post("/api/settlement/run").param("date", "2026-01-15"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Settlement for 2026-01-15 has already been run"));
    }

    @Test
    void getRun_whenFound_returns200() throws Exception {
        LocalDate date = LocalDate.of(2026, 1, 15);
        when(settlementService.getRun(date)).thenReturn(sampleRun(date));

        mockMvc.perform(get("/api/settlement/runs/2026-01-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settlementDate").value("2026-01-15"));
    }

    @Test
    void getRun_whenNotFound_returns404() throws Exception {
        LocalDate date = LocalDate.of(2026, 1, 20);
        when(settlementService.getRun(date))
                .thenThrow(new ResourceNotFoundException("No settlement run found for date " + date));

        mockMvc.perform(get("/api/settlement/runs/2026-01-20"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getObligations_returnsEachClientsObligation() throws Exception {
        LocalDate date = LocalDate.of(2026, 1, 15);
        ClientObligationResponse obligation = new ClientObligationResponse(
                1L, 1L, 7L,
                new BigDecimal("1000.00"), new BigDecimal("0.00"),
                new BigDecimal("1.00"), new BigDecimal("0.30"), new BigDecimal("0.03"),
                new BigDecimal("0.00"), new BigDecimal("0.06"), new BigDecimal("0.15"),
                new BigDecimal("1.54"), new BigDecimal("-1001.54"));
        when(settlementService.getObligations(date)).thenReturn(List.of(obligation));

        mockMvc.perform(get("/api/settlement/obligations").param("date", "2026-01-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(7))
                .andExpect(jsonPath("$[0].netAmount").value(-1001.54));
    }
}
