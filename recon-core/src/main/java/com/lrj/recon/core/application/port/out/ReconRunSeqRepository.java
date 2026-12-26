package com.lrj.recon.core.application.port.out;

/**
 * 持久化端口: 序号原子分配 {@code recon_run_seq} (修补⑦/ADR-12)。
 *
 * <p>scheduler 与 REST 走<b>同一分配路径</b>, 无 {@code MAX(sequence_no)+1} 竞态: 分配在单事务内对
 * {@code (scenario_code, accounting_period)} 行做原子自增并返回本次占用的序号, 并发发起同 (scenario, 账期)
 * 得到互不重复的序号。实现见外圈 {@code JdbcReconRunSeqStore}。
 */
public interface ReconRunSeqRepository {

    /**
     * 为 {@code (scenarioCode, accountingPeriod)} 原子分配下一个序号 (从 1 起, 严格递增, 并发不重复)。
     */
    int nextSequence(String scenarioCode, String accountingPeriod);
}
