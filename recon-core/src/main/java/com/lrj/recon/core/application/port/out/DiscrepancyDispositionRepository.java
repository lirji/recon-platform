package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.ConflictException;
import com.lrj.recon.core.domain.model.DiscrepancyDisposition;

import java.util.List;
import java.util.Optional;

/**
 * 持久化端口: 人工处置 {@code discrepancy_disposition} (按 fingerprint 唯一, version 乐观锁)。
 * 本表永不被重跑删除 (ADR-7)。
 */
public interface DiscrepancyDispositionRepository {

    /**
     * 幂等 upsert (按 {@code uk_disp(fingerprint)}):
     * <ul>
     *   <li>不存在 → 插入 (期望 {@code version=0});</li>
     *   <li>已存在 → 条件更新 {@code WHERE fingerprint=? AND version=disposition.version()}, 落库 version+1;
     *       若版本已被他人推进 (影响行数 ≠ 1) 抛 {@link ConflictException} (对应 REST 409)。</li>
     * </ul>
     */
    void upsert(DiscrepancyDisposition disposition) throws ConflictException;

    /** 按 fingerprint 查询当前处置, 不存在返回 {@link Optional#empty()}。 */
    Optional<DiscrepancyDisposition> findByFingerprint(String fingerprint);

    /**
     * 列出某 {@code (scenarioCode, accountingPeriod)} 下<b>非 STALE</b> (仍存活) 的全部处置,
     * 供重跑收敛 (A1) 逐条判定 re-link / 标 STALE。
     */
    List<DiscrepancyDisposition> findLiveByScenarioPeriod(String scenarioCode, String accountingPeriod);

    /**
     * 重跑收敛·A1①: 差异仍在 → re-link, 仅更新 {@code last_seen_run_id} 与 {@code updated_at},
     * <b>保持状态与 version 不变</b>；仅当当前 version 等于 {@code expectedVersion} 时更新，避免覆盖并发人工动作。
     * @return 更新成功返回 true；version/status 已变化返回 false。
     */
    boolean relink(String fingerprint, String lastSeenRunId, int expectedVersion);

    /**
     * 重跑收敛·A1②/③: 处置过但重算后差异消失 (或 type 变致 fingerprint 悬空) → 置 {@code STALE} 自动关闭,
     * 更新 {@code last_seen_run_id}、bump version; 已是 STALE 或 version 已被并发推进时不处理。
     * @return 成功置 STALE 返回 true；未命中条件返回 false。
     */
    boolean markStale(String fingerprint, String lastSeenRunId, int expectedVersion);
}
