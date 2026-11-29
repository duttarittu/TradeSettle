package com.tradesettle.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.tradesettle.dto.InstrumentCreateRequest;
import com.tradesettle.dto.InstrumentPriceUpdateRequest;
import com.tradesettle.dto.InstrumentResponse;
import com.tradesettle.service.InstrumentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/instruments")
@Tag(name = "Instruments", description = "Instrument reference data")
public class InstrumentController {

    private final InstrumentService instrumentService;

    public InstrumentController(InstrumentService instrumentService) {
        this.instrumentService = instrumentService;
    }

    @GetMapping
    @Operation(summary = "List instruments", description = "Returns a paginated list of instruments")
    public Page<InstrumentResponse> list(Pageable pageable) {
        return instrumentService.list(pageable);
    }

    @GetMapping("/{symbol}")
    @Operation(summary = "Get an instrument by symbol")
    public InstrumentResponse getBySymbol(@PathVariable String symbol) {
        return instrumentService.getBySymbol(symbol);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an instrument", description = "Admin-only once security is added")
    public InstrumentResponse create(@Valid @RequestBody InstrumentCreateRequest request) {
        return instrumentService.create(request);
    }

    @PatchMapping("/{symbol}/price")
    @Operation(summary = "Update an instrument's last price")
    public InstrumentResponse updatePrice(@PathVariable String symbol,
                                           @Valid @RequestBody InstrumentPriceUpdateRequest request) {
        return instrumentService.updatePrice(symbol, request);
    }
}
