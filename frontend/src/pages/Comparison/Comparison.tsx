import React, { useMemo, useState } from 'react';
import { Alert, Button, Card, Col, Row, Select, Space, Spin, Table, Tag, Typography } from 'antd';
import {
    BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer,
    RadarChart, Radar, PolarGrid, PolarAngleAxis, PolarRadiusAxis,
} from 'recharts';
import { useQuery } from '@tanstack/react-query';
import { useComparison } from '../../hooks/useComparison';
import type { ExperimentResponse, IterationResponse, PagedResponse, ProjectResponse, SuccessEnvelope } from '../../types/api';
import apiClient, { unwrap } from '../../services/apiClient';
import {
    type ComparisonBasketItem,
    formatComparisonLabel,
    formatProjectOptionLabel,
    isExternalProject,
} from './comparisonUtils';

const { Title } = Typography;

const Comparison: React.FC = () => {
    const [selectedProject, setSelectedProject] = useState<string | undefined>();
    const [selectedExperiment, setSelectedExperiment] = useState<string | undefined>();
    const [pendingIterationIds, setPendingIterationIds] = useState<string[]>([]);
    const [basket, setBasket] = useState<ComparisonBasketItem[]>([]);

    const projects = useQuery<ProjectResponse[]>({
        queryKey: ['projects'],
        queryFn: async (): Promise<ProjectResponse[]> => {
            const res = await apiClient.get<SuccessEnvelope<PagedResponse<ProjectResponse>>>(
                '/projects?size=100'
            );
            return unwrap(res).content;
        },
    });

    const experiments = useQuery<ExperimentResponse[]>({
        queryKey: ['experiments', selectedProject],
        queryFn: (): Promise<ExperimentResponse[]> =>
            apiClient.get<SuccessEnvelope<ExperimentResponse[]>>(`/projects/${selectedProject}/experiments`).then(r => r.data.data),
        enabled: !!selectedProject,
    });

    const iterations = useQuery<IterationResponse[]>({
        queryKey: ['iterations', selectedExperiment],
        queryFn: (): Promise<IterationResponse[]> =>
            apiClient.get<SuccessEnvelope<IterationResponse[]>>(`/experiments/${selectedExperiment}/iterations`).then(r => r.data.data),
        enabled: !!selectedExperiment,
    });

    const basketIterationIds = useMemo(() => basket.map((item) => item.iterationId), [basket]);
    const { data: metrics, isLoading } = useComparison(basketIterationIds);

    const displayNameByIterationId = useMemo(
        () => new Map(basket.map((item) => [item.iterationId, formatComparisonLabel(item)])),
        [basket]
    );

    const enrichedMetrics = useMemo(
        () => metrics?.map((metric) => ({
            ...metric,
            displayName: displayNameByIterationId.get(metric.iterationId) ?? metric.iterationName,
        })),
        [metrics, displayNameByIterationId]
    );

    const handleProjectChange = (projectId: string) => {
        setSelectedProject(projectId);
        setSelectedExperiment(undefined);
        setPendingIterationIds([]);
    };

    const handleExperimentChange = (experimentId: string) => {
        setSelectedExperiment(experimentId);
        setPendingIterationIds([]);
    };

    const handleAddToComparison = () => {
        const project = projects.data?.find((p) => p.id === selectedProject);
        if (!project || pendingIterationIds.length === 0) {
            return;
        }

        const newItems: ComparisonBasketItem[] = pendingIterationIds
            .filter((id) => !basket.some((item) => item.iterationId === id))
            .map((id) => {
                const iteration = iterations.data?.find((i) => i.id === id);
                return {
                    iterationId: id,
                    iterationName: iteration?.name ?? id,
                    projectName: project.name,
                    sourceType: project.sourceType,
                };
            });

        setBasket((prev) => [...prev, ...newItems]);
        setPendingIterationIds([]);
    };

    const handleRemoveFromBasket = (iterationId: string) => {
        setBasket((prev) => prev.filter((item) => item.iterationId !== iterationId));
    };

    const columns = [
        { title: 'Iteration', dataIndex: 'displayName', key: 'displayName' },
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

    const RADAR_COLORS = ['#1677ff', '#52c41a', '#fa8c16', '#eb2f96'];

    const selectedProjectData = projects.data?.find((p) => p.id === selectedProject);

    return (
        <div>
            <Title level={3}>Iteration Comparison</Title>

            <Row gutter={[16, 16]} style={{ marginBottom: 24 }}>
                <Col xs={24} sm={8}>
                    <Select
                        style={{ width: '100%' }}
                        placeholder="Select Project"
                        loading={projects.isLoading}
                        value={selectedProject}
                        onChange={handleProjectChange}
                        options={projects.data?.map((p) => ({
                            label: formatProjectOptionLabel(p),
                            value: p.id,
                        })) ?? []}
                        optionRender={(option) => {
                            const project = projects.data?.find((p) => p.id === option.value);
                            return (
                                <Space>
                                    <span>{option.label}</span>
                                    {project && isExternalProject(project) && (
                                        <Tag color="orange">External</Tag>
                                    )}
                                </Space>
                            );
                        }}
                        aria-label="Select Project"
                    />
                </Col>
                <Col xs={24} sm={8}>
                    <Select
                        style={{ width: '100%' }}
                        placeholder="Select Experiment"
                        loading={experiments.isLoading}
                        disabled={!selectedProject}
                        value={selectedExperiment}
                        onChange={handleExperimentChange}
                        options={experiments.data?.map((e) => ({ label: e.name, value: e.id })) ?? []}
                        aria-label="Select Experiment"
                    />
                </Col>
                <Col xs={24} sm={8}>
                    <Select
                        mode="multiple"
                        style={{ width: '100%' }}
                        placeholder="Select iterations to add"
                        loading={iterations.isLoading}
                        disabled={!selectedExperiment}
                        value={pendingIterationIds}
                        onChange={setPendingIterationIds}
                        options={iterations.data?.map((i) => ({ label: i.name, value: i.id })) ?? []}
                        aria-label="Select Iterations"
                    />
                </Col>
            </Row>

            <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
                <Col xs={24}>
                    <Space wrap>
                        <Button
                            type="primary"
                            onClick={handleAddToComparison}
                            disabled={!selectedProject || !selectedExperiment || pendingIterationIds.length === 0}
                        >
                            Add to comparison
                        </Button>
                        {selectedProjectData && isExternalProject(selectedProjectData) && (
                            <Tag color="orange">External project selected</Tag>
                        )}
                    </Space>
                </Col>
            </Row>

            {basket.length > 0 && (
                <Row style={{ marginBottom: 16 }}>
                    <Col xs={24}>
                        <Space wrap aria-label="Comparison basket">
                            {basket.map((item) => (
                                <Tag
                                    key={item.iterationId}
                                    closable
                                    onClose={() => handleRemoveFromBasket(item.iterationId)}
                                    color={item.sourceType === 'EXTERNAL' ? 'orange' : 'blue'}
                                >
                                    {formatComparisonLabel(item)}
                                </Tag>
                            ))}
                        </Space>
                    </Col>
                </Row>
            )}

            {basket.length === 1 && (
                <Alert
                    type="warning"
                    message="Add at least one more iteration to compare"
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
