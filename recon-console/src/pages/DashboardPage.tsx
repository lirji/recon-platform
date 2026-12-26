import { Suspense, lazy, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { AlertOutlined, AuditOutlined, CheckCircleOutlined, ClockCircleOutlined, PlusOutlined } from '@ant-design/icons'
import { Button, Card, Col, Grid, Row, Space, Table, Typography } from 'antd'
import { useNavigate } from 'react-router-dom'
import { getDashboard } from '../api/recon'
import type { RunSummary } from '../api/types'
import { ErrorState, PageSkeleton } from '../components/common/AsyncState'
import { MetricCard } from '../components/common/MetricCard'
import { PageHeader } from '../components/common/PageHeader'
import { RunStatusTag } from '../components/common/StatusTag'
import { LaunchRunModal } from '../components/runs/LaunchRunModal'
import { RunDetailDrawer } from '../components/runs/RunDetailDrawer'
import { useAuth } from '../auth/AuthContext'
import { errorMessage, formatCount, formatDateTime } from '../utils/format'

// 懒加载图表: echarts 是首屏(dashboard)上最重的可延后依赖, 拆成独立 chunk 并按需加载,
// 让指标卡片/表格先渲染, 图表随后流式进入 (Suspense fallback 占位保持布局稳定)。
const DiscrepancyPieChart = lazy(() =>
  import('../components/dashboard/DiscrepancyPieChart').then((m) => ({ default: m.DiscrepancyPieChart })),
)

export function DashboardPage() {
  const navigate = useNavigate()
  const screens = Grid.useBreakpoint()
  const [launchOpen, setLaunchOpen] = useState(false)
  const canLaunch = useAuth().can('recon.launch')
  const [runId, setRunId] = useState<string | null>(null)
  const dashboard = useQuery({
    queryKey: ['dashboard'],
    queryFn: getDashboard,
    refetchInterval: 30_000,
    refetchIntervalInBackground: false,
  })

  if (dashboard.isPending) return <PageSkeleton />
  if (dashboard.isError) return <ErrorState message={errorMessage(dashboard.error)} onRetry={() => void dashboard.refetch()} />

  const { metrics, discrepancyTypes, recentRuns } = dashboard.data
  const columns = [
    {
      title: '运行编号',
      dataIndex: 'runId',
      render: (value: string) => <Button type="link" className="table-link" onClick={() => setRunId(value)}>{value}</Button>,
    },
    { title: '账期', dataIndex: 'accountingPeriod', width: 120 },
    { title: '状态', dataIndex: 'status', width: 110, render: (status: string) => <RunStatusTag status={status} /> },
    { title: '差异', dataIndex: 'discrepancyCount', width: 90 },
    { title: '待处理', dataIndex: 'openDiscrepancyCount', width: 90 },
    { title: '开始时间（北京时间）', dataIndex: 'startedAt', width: 180, render: formatDateTime },
  ]

  return (
    <>
      <PageHeader
        eyebrow="RECONCILIATION OPERATIONS"
        title="对账运营总览"
        description="每 30 秒自动刷新。选择运行编号查看对账明细。"
        extra={canLaunch ? <Button type="primary" icon={<PlusOutlined />} onClick={() => setLaunchOpen(true)}>发起对账</Button> : undefined}
      />

      <Row className="run-summary" gutter={[16, 16]}>
        <Col xs={12} xl={6}>
          <MetricCard label="累计运行" value={formatCount(metrics.totalRuns)} hint={`${metrics.completedRuns} 次正常完成`} icon={<AuditOutlined />} tone="primary" actionLabel="查看运行" onAction={() => navigate('/runs')} />
        </Col>
        <Col xs={12} xl={6}>
          <MetricCard label="进行中" value={formatCount(metrics.runningRuns)} hint="装载与匹配中的任务" icon={<ClockCircleOutlined />} tone="warning" />
        </Col>
        <Col xs={12} xl={6}>
          <MetricCard label="失败 / 守恒异常" value={formatCount(metrics.failedRuns + metrics.imbalancedRuns)} hint={`${metrics.failedRuns} 失败 · ${metrics.imbalancedRuns} 不平衡`} icon={<AlertOutlined />} tone="error" actionLabel="查看失败运行" onAction={() => navigate('/runs?status=FAILED')} />
        </Col>
        <Col xs={12} xl={6}>
          <MetricCard label="待处理差异" value={formatCount(metrics.openDiscrepancies)} hint={`${metrics.resolvedDiscrepancies} 已核销 · ${metrics.closedDiscrepancies} 已关闭`} icon={<CheckCircleOutlined />} tone={metrics.openDiscrepancies ? 'warning' : 'success'} actionLabel="处理差异" onAction={() => navigate('/discrepancies?status=OPEN')} />
        </Col>
      </Row>

      <Row gutter={[16, 16]} className="dashboard-grid">
        <Col xs={24}>
          <Card
            title="最近运行"
            extra={<Button type="link" onClick={() => navigate('/runs')}>全部运行</Button>}
          >
            {screens.md ? (
              <Table<RunSummary> rowKey="runId" columns={columns} dataSource={recentRuns} pagination={false} size="small" scroll={{ x: 760 }} />
            ) : (
              <Space direction="vertical" size={12} style={{ width: '100%' }}>
                {recentRuns.map((run) => (
                  <button className="mobile-record" key={run.runId} onClick={() => setRunId(run.runId)}>
                    <span><strong>{run.accountingPeriod}</strong><small>{run.runId}</small></span>
                    <RunStatusTag status={run.status} />
                  </button>
                ))}
                {recentRuns.length === 0 && <div className="chart-empty">尚无运行记录</div>}
              </Space>
            )}
          </Card>
        </Col>
        <Col xs={24}>
          <Card title="差异构成" extra={<Typography.Text type="secondary">历史差异 · 选择分类查看明细</Typography.Text>}>
            {discrepancyTypes.length === 0 ? (
              <div className="chart-empty">尚无差异数据</div>
            ) : (
              <Suspense fallback={<div className="chart-empty">图表加载中…</div>}>
                <DiscrepancyPieChart
                  data={discrepancyTypes}
                  onSliceClick={(type) => navigate(`/discrepancies?type=${encodeURIComponent(type)}`)}
                />
              </Suspense>
            )}
          </Card>
        </Col>
      </Row>

      <LaunchRunModal open={launchOpen} onClose={() => setLaunchOpen(false)} onLaunched={setRunId} />
      <RunDetailDrawer runId={runId} onClose={() => setRunId(null)} />
    </>
  )
}
