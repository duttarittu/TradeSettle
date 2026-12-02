package com.tradesettle.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tradesettle.dto.ContractNoteResponse;
import com.tradesettle.security.JwtClaims;
import com.tradesettle.service.ContractNoteService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/contract-notes")
@Tag(name = "Contract notes", description = "Per-client settlement contract notes")
public class ContractNoteController {

    private final ContractNoteService contractNoteService;

    public ContractNoteController(ContractNoteService contractNoteService) {
        this.contractNoteService = contractNoteService;
    }

    @GetMapping
    @Operation(summary = "Get my contract notes for a settlement date", description = "Only ever returns the logged-in user's own notes")
    public List<ContractNoteResponse> getMyNotes(
            @AuthenticationPrincipal JwtClaims principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return contractNoteService.getMyNotes(principal.userId(), date);
    }
}
