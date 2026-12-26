package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.Discrepancy;

import java.util.List;
import java.util.Optional;

/**
 * 持久化端口: 机器判差 {@code discrepancy} 幂等 upsert + 分批清理 + 查询。
 */
public interface DiscrepancyRepository {

    /**
     * 按 {@code uk_disc(run_id, fingerprint)} 幂等 upsert。同一 (run_id, fingerprint) 重复写不产生重复行;
     * BRIDGE_BROKEN / CURRENCY_MISMATCH 等空 match_key/group_key 类型也幂等 (fingerprint 非空)。
     */
    void upsertByFingerprint(Discrepancy discrepancy);

    /**
     * 分批删除某 Run 的<b>机器判差</b> ({@code machine_result=1}, 每次至多 {@code limit} 行), 返回本批实删行数。
     * <b>绝不触碰</b> {@code discrepancy_disposition} / {@code reversal_suggestion} (ADR-7)。
     */
    int deleteOpenMachineByRunBounded(String runId, int limit);

    /** 列出某 Run 的全部机器判差 (报表 / 校验用)。 */
    List<Discrepancy> listByRun(String runId);

    /** 按主键 {@code discrepancy_id} 查询单条机器判差 (人工核销入口据此取 fingerprint/segment/run), 不存在返回空。 */
    Optional<Discrepancy> findById(String discrepancyId);

    /**
     * 判断某 Run 是否仍存在指定 fingerprint，供重跑收敛逐条比对人工处置。
     * 实现必须走 {@code uk_disc(run_id, fingerprint)}，避免把某 Run 全部机器差异加载到内存。
     */
    boolean existsByRunAndFingerprint(String runId, String fingerprint);
}
