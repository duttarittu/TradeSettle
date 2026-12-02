package com.tradesettle.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.ObjectMapper;
import com.tradesettle.config.SecurityTestConfig;
import com.tradesettle.dto.InstrumentCreateRequest;
import com.tradesettle.dto.InstrumentPriceUpdateRequest;
import com.tradesettle.dto.InstrumentResponse;
import com.tradesettle.exception.DuplicateResourceException;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.service.InstrumentService;

// @WebMvcTest slices don't pick up application @Configuration classes, so
// without this import Spring Boot's auto-configured "secure everything"
// default would apply instead of our actual SecurityFilterChain -
// SecurityTestConfig brings in SecurityConfig plus everything its filter
// chain needs (see that class for why plain SecurityConfig isn't enough).
@WebMvcTest(InstrumentController.class)
@Import(SecurityTestConfig.class)
class InstrumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private InstrumentService instrumentService;

    private InstrumentResponse sampleResponse() {
        return new InstrumentResponse(1L, "INFY", "Infosys Ltd", "INE009A01021", new BigDecimal("1850.00"));
    }

    @Test
    @WithMockUser
    void list_returnsPagedInstruments() throws Exception {
        when(instrumentService.list(any())).thenReturn(new PageImpl<>(java.util.List.of(sampleResponse()), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/instruments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].symbol").value("INFY"));
    }

    @Test
    @WithMockUser
    void getBySymbol_whenFound_returns200() throws Exception {
        when(instrumentService.getBySymbol("INFY")).thenReturn(sampleResponse());

        mockMvc.perform(get("/api/instruments/INFY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("INFY"))
                .andExpect(jsonPath("$.lastPrice").value(1850.00));
    }

    @Test
    @WithMockUser
    void getBySymbol_whenNotFound_returns404WithErrorBody() throws Exception {
        when(instrumentService.getBySymbol("MISSING"))
                .thenThrow(new ResourceNotFoundException("Instrument with symbol 'MISSING' not found"));

        mockMvc.perform(get("/api/instruments/MISSING"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Instrument with symbol 'MISSING' not found"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void create_whenValidRequest_returns201() throws Exception {
        InstrumentCreateRequest request =
                new InstrumentCreateRequest("TCS", "Tata Consultancy Services Ltd", "INE467B01029", new BigDecimal("4100.00"));
        when(instrumentService.create(eq(request)))
                .thenReturn(new InstrumentResponse(2L, "TCS", "Tata Consultancy Services Ltd", "INE467B01029", new BigDecimal("4100.00")));

        mockMvc.perform(post("/api/instruments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.symbol").value("TCS"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void create_whenRequestInvalid_returns400() throws Exception {
        String invalidJson = """
                {"symbol": "", "name": "", "isin": "short", "lastPrice": -5}
                """;

        mockMvc.perform(post("/api/instruments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void create_whenSymbolAlreadyExists_returns409() throws Exception {
        InstrumentCreateRequest request =
                new InstrumentCreateRequest("INFY", "Infosys Ltd", "INE009A01021", new BigDecimal("1850.00"));
        when(instrumentService.create(eq(request)))
                .thenThrow(new DuplicateResourceException("Instrument with symbol 'INFY' already exists"));

        mockMvc.perform(post("/api/instruments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void updatePrice_whenFound_returns200() throws Exception {
        InstrumentPriceUpdateRequest request = new InstrumentPriceUpdateRequest(new BigDecimal("1900.00"));
        when(instrumentService.updatePrice(eq("INFY"), eq(request)))
                .thenReturn(new InstrumentResponse(1L, "INFY", "Infosys Ltd", "INE009A01021", new BigDecimal("1900.00")));

        mockMvc.perform(patch("/api/instruments/INFY/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastPrice").value(1900.00));
    }
}
