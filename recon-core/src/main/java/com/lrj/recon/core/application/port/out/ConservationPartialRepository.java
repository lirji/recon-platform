package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.ConservationPartial;

import java.util.List;

/**
 * 持久化端口: 局部守恒结果 {@code recon_report_partial} (M3 单遍守恒, 设计 §6/§8)。
 *
 * <p>每 partition (一个 bucket) 流式累计后落各币种一份 {@link ConservationPartial}, 汇总步再跨 bucket 合并。
 * 幂等键 = {@code (run_id, segment_id, bucket, currency)}: 分区重放/断点续跑重写同键覆盖, 无重复行。
 */
public interface ConservationPartialRepository {

    /**
     * 按 {@code (run_id, segment_id, bucket, currency)} 幂等 upsert 一批局部结果 (存在覆盖, 不存在插入)。
     * 落在 partition 的 chunk 事务内 (与 discrepancy upsert 同一事务); 累计快照为"当前 bucket 已读组的累计值",
     * partition 完成时即为该 bucket 的完整局部结果。
     */
    void savePartials(Iterable<ConservationPartial> partials);

    /** 列出某 Run 的全部局部结果 (汇总步读取, 跨 bucket 合并)。 */
    List<ConservationPartial> listByRun(String runId);

    /**
     * 删除某 bucket 下<b>不属当前 partition 形状</b>的陈旧局部结果 (#1 shape-flip 静默错报修复), 返回实删行数。
     *
     * <p><b>背景</b>: 断点续跑跳过 prepareRunStep → cleanBounded 不清 partial; 若两次运行间 skew 配置变动使某桶在
     * 整桶 ({@code sub_index=-1}) 与二级 sub-bucket ({@code sub_index>=0}) 间翻转, 则该桶两种形状的局部结果会同时
     * 残留, 汇总步双算金额, 而 residual 仍构造性 ≡ 0 骗过 balanced 门禁 (静默翻倍/减半)。
     *
     * <p><b>每 worker 只清自己 bucket 的陈旧行</b> (保 partition 断点续跑: 已完成 partition 的行不被动):
     * <ul>
     *   <li><b>整桶 worker</b> ({@code subIndex < 0}): 删该 bucket 全部 sub-bucket 行 ({@code sub_index >= 0});
     *       本次只写 {@code sub_index=-1} 一行 (整桶唯一 worker, 无并发) → 清掉上次拆分残留。</li>
     *   <li><b>sub-bucket worker</b> ({@code subIndex >= 0}): 删该 bucket 的整桶陈旧行 ({@code sub_index=-1}) 与
     *       超出当前 fanout 的陈旧子分片 ({@code sub_index >= subFanout}); <b>绝不删</b>同形状兄弟子分片
     *       ({@code 0..subFanout-1}), 故并行 sub-worker 间无有害竞争 (删的都是本次不会写入的陈旧行, 幂等)。</li>
     * </ul>
     * 属机器产物, 不碰人工表。
     *
     * @param subIndex   本 worker 的子分片号 ({@code <0} 整桶)
     * @param subFanout  当前形状的子分片总数 (整桶 worker 忽略)
     */
    int deleteStaleBucketPartials(String runId, String segmentId, int bucket, int subIndex, int subFanout);

    /**
     * 分批删除某 Run 的局部结果 (每次至多 {@code limit} 行), 返回本批实删行数。重跑清机器产物时循环调用直到 0
     * (修补③, 避免大事务长锁); <b>局部结果是机器产物</b>, 与 staging/机器判差一同清, 不碰人工表。
     */
    int deleteByRunBounded(String runId, int limit);
}
