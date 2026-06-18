import React, { useMemo, useState } from 'react';
import { Alert, Card, Col, Row, Select, Spin, Table, Typography } from 'antd';
import {
    BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer,
    RadarChart, Radar, PolarGrid, PolarAngleAxis, PolarRadiusAxis,
} from 'recharts';
import { useQuery } from '@tanstack/react-query';
import { useComparison } from '../../hooks/useComparison';
import { fetchAllIterationOptions, type IterationOption } from '../../services/comparisonService';
import type { IterationMetrics } from '../../types/api';

const { Title, Paragraph } = Typography;

type EnrichedMetrics = IterationMetrics & {
    projectName: string;
    experimentName: string;
    displayName: string;
};

const Comparison: React.FC = () => {
    const [selectedIterationIds, setSelectedIterationIds] = useState<string[]>([]);
    const [projectFilter, setProjectFilter] = useState<string | undefined>();

    const iterationOptions = useQuery({
        queryKey: ['comparison', 'iteration-options'],
        queryFn: fetchAllIterationOptions,
    });

    const { data: metrics, isLoading } = useComparison(selectedIterationIds);

    const optionById = useMemo(() => {
        const map = new Map<string, IterationOption>();
        iterationOptions.data?.forEach((option) => map.set(option.value, option));
        return map;
    }, [iterationOptions.data]);

    const projectFilterOptions = useMemo(() => {
        const seen = new Map<string, string>();
        iterationOptions.data?.forEach((option) => {
            seen.set(option.projectId, option.projectName);
        });
        return Array.from(seen.entries()).map(([value, label]) => ({ value, label }));
    }, [iterationOptions.data]);

    const filteredIterationOptions = useMemo(() => {
        if (!iterationOptions.data) return [];
        if (!projectFilter) return iterationOptions.data;
        return iterationOptions.data.filter((option) => option.projectId === projectFilter);
    }, [iterationOptions.data, projectFilter]);

    const enrichedMetrics: EnrichedMetrics[] | undefined = metrics?.map((m) => {
        const option = optionById.get(m.iterationId);
        return {
            ...m,
            projectName: option?.projectName ?? '—',
            experimentName: option?.experimentName ?? '—',
            displayName: option?.label ?? m.iterationName,
        };
    });

    const columns = [
        { title: 'Project', dataIndex: 'projectName', key: 'projectName' },
        { title: 'Experiment', dataIndex: 'experimentName', key: 'experimentName' },
        { title: 'Iteration', dataIndex: 'iterationName', key: 'iterationName' },
        { title: 'Avg Latency (ms)', dataIndex: 'avgLatencyMs', key: 'avgLatencyMs', render: (v: number | null) => v?.toFixed(0) ?? '-' },
        { title: 'Avg Tokens In', dataIndex: 'avgTokensIn', key: 'avgTokensIn', render: (v: number | null) => v?.toFixed(0) ?? '-' },
        { title: 'Avg Tokens Out', dataIndex: 'avgTokensOut', key: 'avgTokensOut', render: (v: number | null) => v?.toFixed(0) ?? '-' },
        { title: 'Tool Call Rate', dataIndex: 'toolCallRate', key: 'toolCallRate', render: (v: number | null) => v?.toFixed(2) ?? '-' },
        { title: 'Est. Cost', dataIndex: 'avgEstimatedCost', key: 'avgEstimatedCost', render: (v: string | null) => v ? `$${Number(v).toFixed(4)}` : '-' },
        { title: 'Interactions', dataIndex: 'interactionCount', key: 'interactionCount' },
    ];

    const barData = enrichedMetrics?.map((m) => ({
        name: m.displayName,
        avgLatencyMs: m.avgLatencyMs ?? 0,
        avgTokensIn: m.avgTokensIn ?? 0,
        avgTokensOut: m.avgTokensOut ?? 0,
    }));

    const radarData = enrichedMetrics && enrichedMetrics.length >= 2 ? [
        { metric: 'Latency', ...Object.fromEntries(enrichedMetrics.map(m => [m.displayName, m.avgLatencyMs ?? 0])) },
        { metric: 'Tokens In', ...Object.fromEntries(enrichedMetrics.map(m => [m.displayName, m.avgTokensIn ?? 0])) },
        { metric: 'Tokens Out', ...Object.fromEntries(enrichedMetrics.map(m => [m.displayName, m.avgTokensOut ?? 0])) },
        { metric: 'Tool Rate', ...Object.fromEntries(enrichedMetrics.map(m => [m.displayName, (m.toolCallRate ?? 0) * 100])) },
    ] : [];

    const RADAR_COLORS = ['#1677ff', '#52c41a', '#fa8c16', '#eb2f96', '#722ed1', '#13c2c2'];

    return (
        <div>
            <Title level={3}>Iteration Comparison</Title>
            <Paragraph type="secondary">
                Select iterations from any project to compare side by side — for example, imported data
                from one project against sample platform data from another.
            </Paragraph>

            <Row gutter={[16, 16]} style={{ marginBottom: 24 }}>
                <Col xs={24} sm={8}>
                    <Select
                        style={{ width: '100%' }}
                        placeholder="Filter by project (optional)"
                        allowClear
                        loading={iterationOptions.isLoading}
                        value={projectFilter}
                        onChange={setProjectFilter}
                        options={projectFilterOptions}
                        aria-label="Filter iterations by project"
                    />
                </Col>
                <Col xs={24} sm={16}>
                    <Select
                        mode="multiple"
                        style={{ width: '100%' }}
                        placeholder="Select iterations to compare (2+, cross-project)"
                        loading={iterationOptions.isLoading}
                        value={selectedIterationIds}
                        onChange={setSelectedIterationIds}
                        options={filteredIterationOptions.map((option) => ({
                            label: option.label,
                            value: option.value,
                        }))}
                        showSearch
                        optionFilterProp="label"
                        aria-label="Select iterations for comparison"
                    />
                </Col>
            </Row>

            {selectedIterationIds.length === 1 && (
                <Alert
                    type="warning"
                    message="Select at least 2 iterations to compare"
                    style={{ marginBottom: 16 }}
                    showIcon
                />
            )}

            {isLoading && <Spin />}

            {enrichedMetrics && enrichedMetrics.length >= 2 && (
                <>
                    <Table
                        dataSource={enrichedMetrics}
                        columns={columns}
                        rowKey="iterationId"
                        pagination={false}
                        style={{ marginBottom: 24 }}
                    />

                    <Row gutter={[16, 16]}>
                        <Col xs={24} lg={12}>
                            <Card title="Latency & Tokens Comparison">
                                <ResponsiveContainer width="100%" height={300}>
                                    <BarChart data={barData}>
                                        <CartesianGrid strokeDasharray="3 3" />
                                        <XAxis dataKey="name" tick={{ fontSize: 11 }} interval={0} angle={-20} textAnchor="end" height={80} />
                                        <YAxis />
                                        <Tooltip />
                                        <Legend />
                                        <Bar dataKey="avgLatencyMs" name="Avg Latency (ms)" fill="#1677ff" />
                                        <Bar dataKey="avgTokensIn" name="Avg Tokens In" fill="#52c41a" />
                                        <Bar dataKey="avgTokensOut" name="Avg Tokens Out" fill="#fa8c16" />
                                    </BarChart>
                                </ResponsiveContainer>
                            </Card>
                        </Col>
                        <Col xs={24} lg={12}>
                            <Card title="Multi-Metric Radar">
                                <ResponsiveContainer width="100%" height={300}>
                                    <RadarChart data={radarData}>
                                        <PolarGrid />
                                        <PolarAngleAxis dataKey="metric" />
                                        <PolarRadiusAxis />
                                        {enrichedMetrics.map((m, idx) => (
                                            <Radar
                                                key={m.iterationId}
                                                name={m.displayName}
                                                dataKey={m.displayName}
                                                stroke={RADAR_COLORS[idx % RADAR_COLORS.length]}
                                                fill={RADAR_COLORS[idx % RADAR_COLORS.length]}
                                                fillOpacity={0.3}
                                            />
                                        ))}
                                        <Legend />
                                        <Tooltip />
                                    </RadarChart>
                                </ResponsiveContainer>
                            </Card>
                        </Col>
                    </Row>
                </>
            )}
        </div>
    );
};

export default Comparison;
