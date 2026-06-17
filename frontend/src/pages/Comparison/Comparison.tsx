import React, { useState } from 'react';
import { Alert, Card, Col, Row, Select, Spin, Table, Typography } from 'antd';
import {
    BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer,
    RadarChart, Radar, PolarGrid, PolarAngleAxis, PolarRadiusAxis,
} from 'recharts';
import { useQuery } from '@tanstack/react-query';
import { useComparison } from '../../hooks/useComparison';
import { fetchIterationCatalog } from '../../services/comparisonService';

const { Title } = Typography;

const Comparison: React.FC = () => {
    const [selectedIterationIds, setSelectedIterationIds] = useState<string[]>([]);

    const catalog = useQuery({
        queryKey: ['iterationCatalog'],
        queryFn: fetchIterationCatalog,
    });

    const { data: metrics, isLoading } = useComparison(selectedIterationIds);

    const columns = [
        { title: 'Iteration', dataIndex: 'iterationName', key: 'iterationName' },
        { title: 'Avg Latency (ms)', dataIndex: 'avgLatencyMs', key: 'avgLatencyMs', render: (v: number | null) => v?.toFixed(0) ?? '-' },
        { title: 'Avg Tokens In', dataIndex: 'avgTokensIn', key: 'avgTokensIn', render: (v: number | null) => v?.toFixed(0) ?? '-' },
        { title: 'Avg Tokens Out', dataIndex: 'avgTokensOut', key: 'avgTokensOut', render: (v: number | null) => v?.toFixed(0) ?? '-' },
        { title: 'Tool Call Rate', dataIndex: 'toolCallRate', key: 'toolCallRate', render: (v: number | null) => v?.toFixed(2) ?? '-' },
        { title: 'Est. Cost', dataIndex: 'avgEstimatedCost', key: 'avgEstimatedCost', render: (v: string | null) => v ? `$${Number(v).toFixed(4)}` : '-' },
        { title: 'Interactions', dataIndex: 'interactionCount', key: 'interactionCount' },
    ];

    const labelByIterationId = new Map(
        (catalog.data ?? []).map((option) => [option.iterationId, option.label])
    );

    const displayName = (iterationId: string, fallback: string) =>
        labelByIterationId.get(iterationId) ?? fallback;

    const barData = metrics?.map((m) => ({
        name: displayName(m.iterationId, m.iterationName),
        avgLatencyMs: m.avgLatencyMs ?? 0,
        avgTokensIn: m.avgTokensIn ?? 0,
        avgTokensOut: m.avgTokensOut ?? 0,
    }));

    const radarData = metrics && metrics.length >= 2 ? [
        { metric: 'Latency', ...Object.fromEntries(metrics.map(m => [displayName(m.iterationId, m.iterationName), m.avgLatencyMs ?? 0])) },
        { metric: 'Tokens In', ...Object.fromEntries(metrics.map(m => [displayName(m.iterationId, m.iterationName), m.avgTokensIn ?? 0])) },
        { metric: 'Tokens Out', ...Object.fromEntries(metrics.map(m => [displayName(m.iterationId, m.iterationName), m.avgTokensOut ?? 0])) },
        { metric: 'Tool Rate', ...Object.fromEntries(metrics.map(m => [displayName(m.iterationId, m.iterationName), (m.toolCallRate ?? 0) * 100])) },
    ] : [];

    const RADAR_COLORS = ['#1677ff', '#52c41a', '#fa8c16', '#eb2f96'];

    return (
        <div>
            <Title level={3}>Iteration Comparison</Title>

            <Row gutter={[16, 16]} style={{ marginBottom: 24 }}>
                <Col xs={24}>
                    <Select
                        mode="multiple"
                        style={{ width: '100%' }}
                        placeholder="Select iterations from any project (2+)"
                        loading={catalog.isLoading}
                        onChange={setSelectedIterationIds}
                        value={selectedIterationIds}
                        options={catalog.data?.map((option) => ({
                            label: option.label,
                            value: option.iterationId,
                        })) ?? []}
                        aria-label="Select Iterations"
                        showSearch
                        optionFilterProp="label"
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

            {metrics && metrics.length >= 2 && (
                <>
                    <Table
                        dataSource={metrics.map((m) => ({
                            ...m,
                            iterationName: displayName(m.iterationId, m.iterationName),
                        }))}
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
                                        <XAxis dataKey="name" />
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
                                        {metrics.map((m, idx) => {
                                            const name = displayName(m.iterationId, m.iterationName);
                                            return (
                                                <Radar
                                                    key={m.iterationId}
                                                    name={name}
                                                    dataKey={name}
                                                    stroke={RADAR_COLORS[idx % RADAR_COLORS.length]}
                                                    fill={RADAR_COLORS[idx % RADAR_COLORS.length]}
                                                    fillOpacity={0.3}
                                                />
                                            );
                                        })}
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
