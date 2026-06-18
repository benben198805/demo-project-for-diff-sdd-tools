import React, { useCallback, useState } from 'react';
import { Row, Col, Card, DatePicker, Typography, Spin, Space, notification } from 'antd';
import type { RangePickerProps } from 'antd/es/date-picker';
import type { Dayjs } from 'dayjs';
import { useQueryClient } from '@tanstack/react-query';
import { useDashboard } from '../../hooks/useDashboard';
import { useProjectContext } from '../../context/ProjectContext';
import MetricCard from '../../components/MetricCard';
import EmptyState from '../../components/EmptyState';
import CsvUpload from '../../components/CsvUpload';
import TimelineChart from '../../components/charts/TimelineChart';
import TokensByModelChart from '../../components/charts/TokensByModelChart';
import LatencyDistributionChart from '../../components/charts/LatencyDistributionChart';
import ToolUsageChart from '../../components/charts/ToolUsageChart';
import { downloadSampleCsv, triggerSampleDownload } from '../../services/importService';
import type { ImportResultResponse } from '../../types/api';

const { RangePicker } = DatePicker;
const { Title, Link } = Typography;

const Dashboard: React.FC = () => {
    const { selectedProjectId } = useProjectContext();
    const [dateRange, setDateRange] = useState<[Dayjs | null, Dayjs | null] | null>(null);
    const [sampleDownloading, setSampleDownloading] = useState(false);
    const queryClient = useQueryClient();

    const from = dateRange?.[0]?.toISOString();
    const to = dateRange?.[1]?.toISOString();
    const filters = { projectId: selectedProjectId ?? undefined, from, to };

    const { summary, timeline, tokensByModel, latencyDistribution, toolUsage } = useDashboard(filters);

    const handleRangeChange: RangePickerProps['onChange'] = (dates) => {
        setDateRange(dates as [Dayjs | null, Dayjs | null] | null);
    };

    const handleImportComplete = useCallback((result: ImportResultResponse) => {
        queryClient.invalidateQueries({ queryKey: ['dashboard'] });
        queryClient.invalidateQueries({ queryKey: ['projects'] });
        queryClient.invalidateQueries({ queryKey: ['interactions'] });
        notification.success({
            message: 'Import complete',
            description: `Imported ${result.importedCount} row(s). Re-uploading the same file will append duplicate interactions.`,
        });
    }, [queryClient]);

    const handleSampleDownload = async () => {
        setSampleDownloading(true);
        try {
            const blob = await downloadSampleCsv();
            triggerSampleDownload(blob);
        } catch {
            notification.error({ message: 'Failed to download sample CSV' });
        } finally {
            setSampleDownloading(false);
        }
    };

    const noData = summary.data?.totalInteractions === 0;

    return (
        <div>
            <Row justify="space-between" align="middle" style={{ marginBottom: 24 }} gutter={[16, 16]}>
                <Col>
                    <Title level={3} style={{ margin: 0 }} aria-label="Dashboard">Dashboard</Title>
                </Col>
                <Col>
                    <Space wrap align="center">
                        <Link onClick={handleSampleDownload} disabled={sampleDownloading}>
                            Download sample CSV
                        </Link>
                        <CsvUpload onImportComplete={handleImportComplete} />
                        <RangePicker
                            onChange={handleRangeChange}
                            aria-label="Date range filter"
                        />
                    </Space>
                </Col>
            </Row>

            <Row gutter={[16, 16]} style={{ marginBottom: 24 }}>
                <Col xs={24} sm={12} lg={6}>
                    <MetricCard
                        title="Total Interactions"
                        value={summary.data?.totalInteractions}
                        loading={summary.isLoading}
                    />
                </Col>
                <Col xs={24} sm={12} lg={6}>
                    <MetricCard
                        title="Avg Latency"
                        value={summary.data?.avgLatencyMs ?? undefined}
                        suffix="ms"
                        precision={0}
                        loading={summary.isLoading}
                    />
                </Col>
                <Col xs={24} sm={12} lg={6}>
                    <MetricCard
                        title="Total Tokens"
                        value={summary.data?.totalTokens ?? undefined}
                        loading={summary.isLoading}
                    />
                </Col>
                <Col xs={24} sm={12} lg={6}>
                    <MetricCard
                        title="Estimated Cost"
                        value={summary.data?.totalEstimatedCost != null ? Number(summary.data.totalEstimatedCost) : undefined}
                        prefix="$"
                        precision={4}
                        loading={summary.isLoading}
                    />
                </Col>
            </Row>

            {noData && !summary.isLoading ? (
                <EmptyState
                    description="No interactions found. Ingest some data or adjust the date range."
                    showLoadSampleData
                />
            ) : (
                <Row gutter={[16, 16]}>
                    <Col xs={24} lg={12}>
                        <Card title="Interactions Over Time">
                            {timeline.isLoading ? <Spin /> : (
                                timeline.data && timeline.data.length > 0
                                    ? <TimelineChart data={timeline.data} />
                                    : <EmptyState />
                            )}
                        </Card>
                    </Col>
                    <Col xs={24} lg={12}>
                        <Card title="Tokens by Model">
                            {tokensByModel.isLoading ? <Spin /> : (
                                tokensByModel.data && tokensByModel.data.length > 0
                                    ? <TokensByModelChart data={tokensByModel.data} />
                                    : <EmptyState />
                            )}
                        </Card>
                    </Col>
                    <Col xs={24} lg={12}>
                        <Card title="Latency Distribution">
                            {latencyDistribution.isLoading ? <Spin /> : (
                                latencyDistribution.data && latencyDistribution.data.length > 0
                                    ? <LatencyDistributionChart data={latencyDistribution.data} />
                                    : <EmptyState />
                            )}
                        </Card>
                    </Col>
                    <Col xs={24} lg={12}>
                        <Card title="Tool Usage">
                            {toolUsage.isLoading ? <Spin /> : (
                                toolUsage.data && toolUsage.data.length > 0
                                    ? <ToolUsageChart data={toolUsage.data} />
                                    : <EmptyState />
                            )}
                        </Card>
                    </Col>
                </Row>
            )}
        </div>
    );
};

export default Dashboard;
