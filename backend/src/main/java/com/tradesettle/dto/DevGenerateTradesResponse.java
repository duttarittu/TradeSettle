package com.tradesettle.dto;

import java.time.LocalDate;

public record DevGenerateTradesResponse(int usersCreated, int tradesCreated, LocalDate date) {
}
