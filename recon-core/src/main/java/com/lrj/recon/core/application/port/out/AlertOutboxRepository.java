package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.AlertOutbox;

import java.time.Instant;
import java.util.List;

/**
 * 持久化端口: 告警发件箱 {@code alert_outbox} (按 idempotencyKey 幂等 + 中继状态流转, ADR-10)。
 */
public interface AlertOutboxRepository {

    /**
     * 幂等插入 (按 {@code uk_outbox(idempotency_key)}): 首次插入返回 {@code true};
     * 已存在返回 {@code false}, chunk 重试不重复入队。
     */
    boolean insertIfAbsent(AlertOutbox entry);

    /** 列出待投递条目 ({@code status=PENDING})。 */
    List<AlertOutbox> listPending();

    /**
     * 列出可中继投递条目 (状态 {@code PENDING} 或 {@code FAILED} 且 {@code attempt < maxAttempt}),
     * 供 alertRelayStep 首投与 {@code @Scheduled} 补投共用; 超过 {@code maxAttempt} 的失败条目视为死信不再补投。
     */
    List<AlertOutbox> listRetryable(int maxAttempt);

    /** 中继投递成功: 置 {@code SENT} + {@code sent_at}。 */
    void markSent(String id, Instant sentAt);

    /** 中继投递失败: 置 {@code FAILED} 并递增 {@code attempt} (供 @Scheduled 补投)。 */
    void markFailed(String id);
}
