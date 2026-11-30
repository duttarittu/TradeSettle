package com.tradesettle.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tradesettle.dto.ChargesPreviewRequest;
import com.tradesettle.dto.ChargesPreviewResponse;
import com.tradesettle.service.ChargesService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/charges")
@Tag(name = "Charges", description = "Statutory charge calculation")
public class ChargesController {

    private final ChargesService chargesService;

    public ChargesController(ChargesService chargesService) {
        this.chargesService = chargesService;
    }

    @PostMapping("/preview")
    @Operation(summary = "Preview charges for a hypothetical trade",
            description = "Returns the full charge breakdown plus total cost (buy) or net proceeds (sell). Does not place a trade.")
    public ChargesPreviewResponse preview(@Valid @RequestBody ChargesPreviewRequest request) {
        return chargesService.preview(request);
    }
}
