package com.lrj.recon.core.application.port.out;

import com.lrj.recon.core.domain.model.ReconRecord;
import com.lrj.recon.core.domain.model.Side;
import com.lrj.recon.core.spi.RecordCursor;

import java.util.Map;

/**
 * 持久化端口: staging 表 {@code recon_record} 批插 + sort-merge 游标 + 分批清理。
 *
 * <p>排序介质是 DB (idx_merge), 不在内存全量排序 (设计 §6)。
 */
public interface ReconRecordRepository {

    /** 批量插入标准化记录 (JdbcTemplate batchUpdate, 每 chunk 一批)。 */
    void batchInsert(Iterable<ReconRecord> records);

    /**
     * 打开某 (run, segment, side, bucket) 桶的<b>惰性前向游标</b>, 按 {@code match_key} 升序 (DB 落盘排序)。
     * 驱动 {@link com.lrj.recon.core.domain.service.SortMergeJoiner}; 调用方用完必须 {@link RecordCursor#close()}。
     *
     * <p><b>M3 分桶并行的每 partition 游标</b> (每个 partition 绑定一个 bucket)。排序用<b>可移植的
     * {@code ORDER BY (match_key IS NULL), match_key}</b> (与 {@link #cursorBySegmentSide} 一致): 非空键升序在前、
     * null 键排最后, 消除 MySQL NULLS FIRST 与 PG NULLS LAST 的方言差异。<b>注意 refine 不变式允许 null match_key</b>
     * (M4 {@code SpineBridgeKeyExtractor} 的 spine 缺记录侧会产 null 键, 分桶键=非空 group_key 仍落本桶),
     * {@link com.lrj.recon.core.domain.service.SortMergeJoiner} 拒 null 键, 故 null 相位由 {@code SegmentGroupCursor}
     * 路由出 join——<b>切勿</b>据"单桶无 null 键"把排序改回纯 {@code ORDER BY match_key} (MySQL 会把 null 排到桶头, 破坏归并)。
     * match_key 列 collation 已在 DDL 层 pin 为二进制/码点序 (遗留②), 与 Java {@code MatchKey.compareTo} 对齐;
     * 前导 {@code (match_key IS NULL)} 表达式使 MySQL 无法纯索引产序 (轻微 filesort)——单桶行数有界, <b>正确性优先于免 filesort</b>
     * (见 docs/KNOWN_ISSUES.md; 未来可用 {@code WHERE match_key IS NOT NULL} 拆分查询同时拿到索引有序与 null 正确性)。
     * M2 单线程用 {@link #cursorBySegmentSide(String, String, Side)}。
     */
    RecordCursor cursor(String runId, String segmentId, Side side, int bucket);

    /**
     * 打开某 (run, segment, side) <b>全桶惰性前向游标</b> (M2 单线程无 partition): 按 {@code match_key} 升序,
     * <b>null match_key 排在最后</b> (可移植 {@code ORDER BY (match_key IS NULL), match_key}, 消除 MySQL NULLS
     * FIRST 与 PG NULLS LAST 的方言差异, 隐患①)。真流式 (MySQL forward-only + fetchSize=Integer.MIN_VALUE),
     * 常量内存。调用方用完必须 {@link RecordCursor#close()}。
     */
    RecordCursor cursorBySegmentSide(String runId, String segmentId, Side side);

    /**
     * 分批删除某 Run 的 staging 记录 (每次至多 {@code limit} 行), 返回本批实删行数。
     * 循环调用直到返回 0, 避免千万级大事务长锁 (修补③)。
     */
    int deleteByRunBounded(String runId, int limit);

    /**
     * 某 (run, segment) 下<b>每个 bucket 的行数</b> (LEFT+RIGHT 合计, 键=bucket)。供 M3 数据倾斜检测
     * (设计 §6): 单 bucket 行数远超均值即热点, 触发日志与可选二级 sub-bucket。一次分组聚合查询, 非全量拉行。
     */
    Map<Integer, Long> bucketRowCounts(String runId, String segmentId);
}
