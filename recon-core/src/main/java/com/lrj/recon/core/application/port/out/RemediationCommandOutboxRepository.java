package com.lrj.recon.core.application.port.out;

import java.time.Instant;
import java.util.List;

public interface RemediationCommandOutboxRepository {
    boolean enqueue(String tenantId, String commandId, String suggestionId, String idempotencyKey,
                    String payloadHash, String payload, Instant now);
    java.util.Optional<String> findSuggestionId(String tenantId, String commandId);
    List<Command> claimDue(String workerId, Instant now, int limit);
    void markPublished(String tenantId, String commandId, String workerId, Instant now);
    void markFailed(String tenantId, String commandId, String workerId, Instant nextAttempt,
                    int maxAttempts, String error);

    record Command(String tenantId, String commandId, String suggestionId, String payload, int attemptCount) {}
}
