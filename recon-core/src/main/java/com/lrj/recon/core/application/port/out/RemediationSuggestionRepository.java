package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.RemediationSuggestion;

import java.util.Optional;

public interface RemediationSuggestionRepository {
    boolean insert(RemediationSuggestion suggestion);
    Optional<RemediationSuggestion> find(String tenantId, String suggestionId);
    boolean updateExpectedVersion(RemediationSuggestion suggestion, long expectedVersion, String approvalRef);
}
