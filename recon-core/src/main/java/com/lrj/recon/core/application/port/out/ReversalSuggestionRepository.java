package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.ReversalStatus;
import com.lrj.recon.core.domain.model.ReversalSuggestion;

import java.util.Optional;

/**
 * 持久化端口: 冲正建议 {@code reversal_suggestion} (按 idempotencyKey 幂等)。本表永不被重跑删除 (ADR-7)。
 */
public interface ReversalSuggestionRepository {

    /** 按主键 id 读一条冲正建议(供 B3 执行前查状态/取详情);不存在返回 empty。 */
    Optional<ReversalSuggestion> find(String id);

    /**
     * 幂等插入 (按 {@code uk_rev(idempotency_key)}): 首次插入返回 {@code true};
     * 已存在 (幂等命中) 返回 {@code false}, 不产生重复行、不抛异常。
     */
    boolean insertIfAbsent(ReversalSuggestion suggestion);

    /**
     * B5 审批终局: 按 {@code id} 更新状态 (SUGGESTED→CONFIRMED/DISCARDED) 与审批人。返回受影响行数
     * (0 = 无此 id)。<b>只改状态/操作人, 不删不动金额与身份</b> (ADR-7)。
     *
     * <p>3 参重载委托到 4 参 (note=null): 供 B3 执行 (EXECUTED/EXECUTION_FAILED) 等无审批意见的场景调用,
     * note=null 时实现层<b>不覆盖</b>已有 {@code decision_note} (COALESCE), 故执行不抹掉 B5 审批留痕。
     */
    default int updateStatus(String id, ReversalStatus status, String operator) {
        return updateStatus(id, status, operator, null);
    }

    /**
     * B5 审批终局 (带审批意见): 更新状态/审批人, 并落地 {@code decision_note}。{@code note} 为 null 时
     * <b>不覆盖</b>已有留痕 (实现用 COALESCE)。<b>只改状态/操作人/留痕, 不删不动金额与身份</b> (ADR-7)。
     */
    int updateStatus(String id, ReversalStatus status, String operator, String note);
}
