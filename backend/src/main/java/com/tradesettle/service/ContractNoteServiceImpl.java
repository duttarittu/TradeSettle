package com.tradesettle.service;

import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tradesettle.dto.ContractNoteResponse;
import com.tradesettle.entity.ClientObligation;
import com.tradesettle.entity.ContractNote;
import com.tradesettle.entity.SettlementRun;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.repository.ClientObligationRepository;
import com.tradesettle.repository.ContractNoteRepository;
import com.tradesettle.repository.SettlementRunRepository;
import com.tradesettle.settlement.ContractNoteWriter;
import com.tradesettle.settlement.SettlementCompletedEvent;

@Service
public class ContractNoteServiceImpl implements ContractNoteService {

    private static final Logger log = LoggerFactory.getLogger(ContractNoteServiceImpl.class);

    private final SettlementRunRepository settlementRunRepository;
    private final ClientObligationRepository clientObligationRepository;
    private final ContractNoteRepository contractNoteRepository;
    private final ContractNoteWriter contractNoteWriter;

    public ContractNoteServiceImpl(SettlementRunRepository settlementRunRepository,
                                    ClientObligationRepository clientObligationRepository,
                                    ContractNoteRepository contractNoteRepository,
                                    ContractNoteWriter contractNoteWriter) {
        this.settlementRunRepository = settlementRunRepository;
        this.clientObligationRepository = clientObligationRepository;
        this.contractNoteRepository = contractNoteRepository;
        this.contractNoteWriter = contractNoteWriter;
    }

    // @Async("notificationExecutor") runs this whole method on the notify-N
    // pool, off the thread that published the event (the settlement thread),
    // so building/logging/saving every client's note never adds to
    // settlement's own time. Not @Transactional itself: it only orchestrates
    // a read (via the repositories' own transactional proxies) and delegates
    // each client's write to contractNoteWriter - a different bean, so its
    // own @Transactional actually applies (see ContractNoteWriter).
    @Async("notificationExecutor")
    @EventListener
    public void onSettlementCompleted(SettlementCompletedEvent event) {
        SettlementRun settlementRun = settlementRunRepository.findById(event.settlementRunId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Settlement run " + event.settlementRunId() + " not found"));

        List<ClientObligation> obligations = clientObligationRepository.findBySettlementRun_Id(event.settlementRunId());
        for (ClientObligation obligation : obligations) {
            try {
                contractNoteWriter.writeAndSave(settlementRun, obligation);
            } catch (Exception e) {
                // One client's note failing to build/save must not stop the
                // rest of the run's clients from getting theirs.
                log.error("Failed to generate a contract note for user {} on settlement run {}",
                        obligation.getUser().getId(), event.settlementRunId(), e);
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContractNoteResponse> getMyNotes(Long userId, LocalDate date) {
        return contractNoteRepository.findByUser_IdAndSettlementRun_SettlementDateOrderByCreatedAtDesc(userId, date)
                .stream()
                .map(note -> toResponse(note, date))
                .toList();
    }

    private ContractNoteResponse toResponse(ContractNote note, LocalDate date) {
        return new ContractNoteResponse(
                note.getId(),
                note.getSettlementRun().getId(),
                date,
                note.getContent(),
                note.getCreatedAt());
    }
}
