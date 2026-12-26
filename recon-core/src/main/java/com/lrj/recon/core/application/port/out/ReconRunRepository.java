package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.ConflictException;
import com.lrj.recon.core.domain.model.ReconRun;

import java.util.Optional;

/**
 * 持久化端口: 执行实例 {@link ReconRun} 的 claim / 查询 / 乐观锁保存。
 *
 * <p>纯接口, 零框架依赖 (ArchUnit 门禁)。实现见外圈 {@code JdbcReconRunStore}。
 */
public interface ReconRunRepository {

    /**
     * 抢占并落库一个新 Run (INSERT)。命中 {@code uk_run(scenario_code, accounting_period, sequence_no)}
     * 或主键重复即抛 {@link ConflictException} —— 挡并发重复 Run。
     */
    void claim(ReconRun run) throws ConflictException;

    /** 按 runId 查询, 不存在返回 {@link Optional#empty()}。 */
    Optional<ReconRun> find(String runId);

    /**
     * 锁定同场景账期的 Run 行，供收敛事务串行化。实现必须以稳定顺序加行锁，并一直持有到调用方事务结束。
     */
    default void lockScenarioPeriod(String tenantId, String scenarioCode, String accountingPeriod) {
        lockScenarioPeriod(scenarioCode, accountingPeriod);
    }

    void lockScenarioPeriod(String scenarioCode, String accountingPeriod);

    /**
     * 当前 Run 是否为同场景账期中 {@code sequence_no} 最大的 Run（不论当前状态）。
     * 新序号一旦进入执行，旧 Run 就不再有资格收敛，避免其迟到结果把较新的机器视图覆盖或错误标为 STALE。
     */
    default boolean isLatestRun(String runId, String tenantId, String scenarioCode, String accountingPeriod) {
        return isLatestRun(runId, scenarioCode, accountingPeriod);
    }

    boolean isLatestRun(String runId, String scenarioCode, String accountingPeriod);

    /**
     * 乐观锁保存: 条件更新 {@code WHERE run_id=? AND revision=expectedRevision}, 落库 revision 置为
     * {@code expectedRevision + 1}。若影响行数 ≠ 1 (revision 已被他人推进 / Run 不存在) 抛 {@link ConflictException}。
     */
    void save(ReconRun run, long expectedRevision) throws ConflictException;
}
