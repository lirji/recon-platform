package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.DiscrepancyAction;

/**
 * 持久化端口: 处置/处理动作审计 {@code discrepancy_action} (按 idempotencyKey 幂等, 设计 §5)。
 * 属人工/处理痕迹, <b>永不被重跑删除</b> (ADR-7)。
 */
public interface DiscrepancyActionRepository {

    /**
     * 幂等插入 (按 {@code uk_action(idempotency_key)}): 首次插入返回 {@code true};
     * 已存在返回 {@code false} (重复触发不重复留痕, 不抛异常)。
     */
    boolean insertIfAbsent(DiscrepancyAction action);
}
