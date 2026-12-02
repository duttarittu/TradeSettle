package com.tradesettle.settlement;

import java.time.Instant;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.tradesettle.entity.ClientObligation;
import com.tradesettle.entity.ContractNote;
import com.tradesettle.entity.SettlementRun;
import com.tradesettle.repository.ContractNoteRepository;

// A separate bean from ContractNoteServiceImpl, for the same reason
// ClientSettlementProcessor is separate from SettlementServiceImpl: @Async
// already means this never runs via self-invocation from the orchestrating
// method (that call goes through the AOP proxy by construction, since it's
// publishEvent() -> Spring's event bus -> this method, not a direct Java
// call) - but @Transactional here still needs to be invoked from a different
// bean than its own caller, exactly like ClientSettlementProcessor, so one
// client's save failure can't roll back another client's already-saved note
// in the same loop.
@Component
public class ContractNoteWriter {

    private static final Logger log = LoggerFactory.getLogger(ContractNoteWriter.class);

    private final ContractNoteRepository contractNoteRepository;

    public ContractNoteWriter(ContractNoteRepository contractNoteRepository) {
        this.contractNoteRepository = contractNoteRepository;
    }

    @Transactional
    public ContractNote writeAndSave(SettlementRun settlementRun, ClientObligation obligation) {
        String content = buildContent(settlementRun.getSettlementDate(), obligation);

        // "Sending" the contract note, for now: log it and persist a row.
        log.info("Contract note for user {} (settlement run {}):\n{}",
                obligation.getUser().getId(), settlementRun.getId(), content);

        ContractNote note = new ContractNote();
        note.setSettlementRun(settlementRun);
        note.setUser(obligation.getUser());
        note.setContent(content);
        note.setCreatedAt(Instant.now());
        return contractNoteRepository.save(note);
    }

    private String buildContent(LocalDate date, ClientObligation obligation) {
        return """
                Contract Note - Settlement %s
                Total Buy Value: %s
                Total Sell Value: %s
                STT: %s
                Brokerage: %s
                Exchange Charges: %s
                SEBI Fee: %s
                GST: %s
                Stamp Duty: %s
                Total Charges: %s
                Net Amount: %s
                """.formatted(date, obligation.getTotalBuyValue(), obligation.getTotalSellValue(),
                obligation.getStt(), obligation.getBrokerage(), obligation.getExchangeCharges(),
                obligation.getSebiFee(), obligation.getGst(), obligation.getStampDuty(),
                obligation.getTotalCharges(), obligation.getNetAmount());
    }
}
