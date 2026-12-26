package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.ReconReport;

import java.util.List;

/**
 * 持久化端口: 勾稽报表 {@code recon_report} (按 {@code uk_report(run_id, segment_id, currency)} 幂等)。
 */
public interface ReconReportRepository {

    /**
     * 保存一批报表行 (按 {@code uk_report} 幂等 upsert: 存在则覆盖, 不存在则插入)。
     * reportStep 单事务写入 (设计 §7)。
     */
    void saveAll(Iterable<ReconReport> reports);

    /** 列出某 Run 的全部报表行。 */
    List<ReconReport> listByRun(String runId);

    /**
     * 分批删除某 Run 的报表行 (每次至多 {@code limit} 行), 返回本批实删行数。重跑清机器产物时循环调用直到 0
     * (#5, 修补③风格: 每批独立事务防大事务长锁)。
     *
     * <p><b>为何必须删而非只靠 upsert 覆盖</b>: reportStep 只对<b>本次仍产出</b>的 (segment, currency) upsert;
     * 若重跑时某 (segment, currency) 的数据整体消失, 该组不再被 upsert 命中, 旧报表行会成为<b>孤儿</b>残留陈旧金额。
     * 故重跑清理阶段先分批删掉全部旧报表行, 再由 reportStep 按本次结果重写。属机器产物, <b>绝不触碰</b>
     * {@code discrepancy_disposition} / {@code reversal_suggestion} (ADR-7)。
     */
    int deleteByRunBounded(String runId, int limit);
}
