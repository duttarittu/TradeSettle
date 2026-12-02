package com.tradesettle.service;

import java.time.LocalDate;
import java.util.List;

import com.tradesettle.dto.ContractNoteResponse;

public interface ContractNoteService {

    List<ContractNoteResponse> getMyNotes(Long userId, LocalDate date);
}
