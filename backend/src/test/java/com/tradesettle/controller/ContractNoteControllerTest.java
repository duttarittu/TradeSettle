package com.tradesettle.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.tradesettle.config.SecurityTestConfig;
import com.tradesettle.dto.ContractNoteResponse;
import com.tradesettle.entity.Role;
import com.tradesettle.security.JwtClaims;
import com.tradesettle.service.ContractNoteService;

// See InstrumentControllerTest for why SecurityTestConfig must be imported here.
// @WithMockUser can't be used for the success case: its principal is Spring
// Security's own UserDetails, not our JwtClaims, so @AuthenticationPrincipal
// JwtClaims would never bind. Building the same UsernamePasswordAuthenticationToken
// JwtAuthenticationFilter itself would build is what actually matches production.
@WebMvcTest(ContractNoteController.class)
@Import(SecurityTestConfig.class)
class ContractNoteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ContractNoteService contractNoteService;

    @Test
    void getMyNotes_returnsOnlyTheCallersNotes() throws Exception {
        LocalDate date = LocalDate.of(2026, 3, 1);
        JwtClaims principal = new JwtClaims(7L, "client@example.com", Role.CLIENT);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_CLIENT")));
        ContractNoteResponse note = new ContractNoteResponse(
                1L, 9L, date, "Contract Note - Settlement 2026-03-01\nNet Amount: 100.00\n", Instant.now());
        when(contractNoteService.getMyNotes(eq(7L), eq(date))).thenReturn(List.of(note));

        mockMvc.perform(get("/api/contract-notes").param("date", "2026-03-01").with(authentication(authentication)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].settlementRunId").value(9))
                .andExpect(jsonPath("$[0].settlementDate").value("2026-03-01"));
    }

    @Test
    void getMyNotes_whenNotAuthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/contract-notes").param("date", "2026-03-01"))
                .andExpect(status().isUnauthorized());
    }
}
