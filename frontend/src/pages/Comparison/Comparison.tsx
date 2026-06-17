import React, { useState } from 'react';
import { Alert, Card, Col, Row, Select, Spin, Table, Typography } from 'antd';
import {
    BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer,
    RadarChart, Radar, PolarGrid, PolarAngleAxis, PolarRadiusAxis,
} from 'recharts';
import { useQuery } from '@tanstack/react-query';
import type { CrossProjectIterationMetrics, ExperimentResponse, IterationResponse, ProjectResponse, SuccessEnvelope } from '../../types/api';
import apiClient from '../../services/apiClient';
import { useProjectContext } from '../../context/ProjectContext';
import PeerProjectImport from '../../components/PeerProjectImport';
import { fetchComparison, fetchCrossProjectComparison } from '../../services/comparisonService';

const { Title } = Typography;

function displayName(m: CrossProjectIterationMetrics): string {
    const label = m.role === 'home' ? 'Home' : 'Peer';
    return `${m.iterationName} (${label})`;
}

const Comparison: React.FC = () => {
    const { selectedProjectId: homeProjectId } = useProjectContext();
    const [homeExperiment, setHomeExperiment] = useState<string | undefined>();
    const [homeIterationIds, setHomeIterationIds] = useState<string[]>([]);

    const [peerProjectId, setPeerProjectId] = useState<string | undefined>();
    const [peerExperiment, setPeerExperiment] = useState<string | undefined>();
    const [peerIterationIds, setPeerIterationIds] = useState<string[]>([]);

    const projects = useQuery<ProjectResponse[]>({
        queryKey: ['projects'],
        queryFn: (): Promise<ProjectResponse[]> =>
            apiClient.get<SuccessEnvelope<ProjectResponse[]>>('/projects?size=100').then(r => {
                const data = r.data.data as unknown as { content?: ProjectResponse[] } | ProjectResponse[];
                return Array.isArray(data) ? data : (data.content ?? []);
            }),
    });

    const homeExperiments = useQuery<ExperimentResponse[]>({
        queryKey: ['experiments', homeProjectId],
        queryFn: (): Promise<ExperimentResponse[]> =>
            apiClient.get<SuccessEnvelope<ExperimentResponse[]>>(`/projects/${homeProjectId}/experiments`).then(r => r.data.data),
        enabled: !!homeProjectId,
    });

    const homeIterations = useQuery<IterationResponse[]>({
        queryKey: ['iterations', homeExperiment],
        queryFn: (): Promise<IterationResponse[]> =>
            apiClient.get<SuccessEnvelope<IterationResponse[]>>(`/experiments/${homeExperiment}/iterations`).then(r => r.data.data),
        enabled: !!homeExperiment,
    });

    const peerExperiments = useQuery<ExperimentResponse[]>({
        queryKey: ['experiments', peerProjectId],
        queryFn: (): Promise<ExperimentResponse[]> =>
            apiClient.get<SuccessEnvelope<ExperimentResponse[]>>(`/projects/${peerProjectId}/experiments`).then(r => r.data.data),
        enabled: !!peerProjectId,
    });

    const peerIterations = useQuery<IterationResponse[]>({
        queryKey: ['iterations', peerExperiment],
        queryFn: (): Promise<IterationResponse[]> =>
            apiClient.get<SuccessEnvelope<IterationResponse[]>>(`/experiments/${peerExperiment}/iterations`).then(r => r.data.data),
        enabled: !!peerExperiment,
    });

    const totalSelected = homeIterationIds.length + peerIterationIds.length;
    const useCrossProject = peerIterationIds.length > 0;

    const metricsQuery = useQuery<CrossProjectIterationMetrics[]>({
        queryKey: ['comparison', useCrossProject, homeIterationIds, peerIterationIds],
        queryFn: async () => {
            if (useCrossProject) {
                return fetchCrossProjectComparison(homeIterationIds, peerIterationIds);
            }
            const sameScope = await fetchComparison(homeIterationIds);
            return sameScope.map((m) => ({ ...m, role: 'home' as const }));
        },
        enabled: totalSelected >= 2,
    });

    const metrics = metricsQuery.data;
    const isLoading = metricsQuery.isLoading;

    const columns = [
        {
            title: 'Iteration',
            dataIndex: 'iterationName',
            key: 'iterationName',
            render: (_: string, record: CrossProjectIterationMetrics) => displayName(record),
        },
        { title: 'Avg Latency (ms)', dataIndex: 'avgLatencyMs', key: 'avgLatencyMs', render: (v: number | null) => v?.toFixed(0) ?? '-' },
        { title: 'Avg Tokens In', dataIndex: 'avgTokensIn', key: 'avgTokensIn', render: (v: number | null) => v?.toFixed(0) ?? '-' },
        { title: 'Avg Tokens Out', dataIndex: 'avgTokensOut', key: 'avgTokensOut', render: (v: number | null) => v?.toFixed(0) ?? '-' },
        { title: 'Tool Call Rate', dataIndex: 'toolCallRate', key: 'toolCallRate', render: (v: number | null) => v?.toFixed(2) ?? '-' },
        { title: 'Est. Cost', dataIndex: 'avgEstimatedCost', key: 'avgEstimatedCost', render: (v: string | null) => v ? `$${Number(v).toFixed(4)}` : '-' },
        { title: 'Interactions', dataIndex: 'interactionCount', key: 'interactionCount' },
    ];

    const barData = metrics?.map((m) => ({
        name: displayName(m),
        avgLatencyMs: m.avgLatencyMs ?? 0,
        avgTokensIn: m.avgTokensIn ?? 0,
        avgTokensOut: m.avgTokensOut ?? 0,
    }));

    const radarData = metrics && metrics.length >= 2 ? [
        { metric: 'Latency', ...Object.fromEntries(metrics.map(m => [displayName(m), m.avgLatencyMs ?? 0])) },
        { metric: 'Tokens In', ...Object.fromEntries(metrics.map(m => [displayName(m), m.avgTokensIn ?? 0])) },
        { metric: 'Tokens Out', ...Object.fromEntries(metrics.map(m => [displayName(m), m.avgTokensOut ?? 0])) },
        { metric: 'Tool Rate', ...Object.fromEntries(metrics.map(m => [displayName(m), (m.toolCallRate ?? 0) * 100])) },
    ] : [];

    const RADAR_COLORS = ['#1677ff', '#52c41a', '#fa8c16', '#eb2f96', '#722ed1', '#13c2c2'];

    const peerProjectOptions = (projects.data ?? []).filter((p) => p.id !== homeProjectId);

    return (
        <div>
            <Title level={3}>Cross-Project Comparison</Title>

            <PeerProjectImport />

            <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
                <Col span={24}>
                    <Typography.Text strong>Home project</Typography.Text>
                    <Typography.Text type="secondary" style={{ marginLeft: 8 }}>
                        (selected in header)
                    </Typography.Text>
                </Col>
                <Col xs={24} sm={12}>
                    <Select
                        style={{ width: '100%' }}
                        placeholder="Select experiment"
                        loading={homeExperiments.isLoading}
                        disabled={!homeProjectId}
                        value={homeExperiment}
                        onChange={(v) => { setHomeExperiment(v); setHomeIterationIds([]); }}
                        options={homeExperiments.data?.map((e) => ({ label: e.name, value: e.id })) ?? []}
                        aria-label="Select home experiment"
                    />
                </Col>
                <Col xs={24} sm={12}>
                    <Select
                        mode="multiple"
                        style={{ width: '100%' }}
                        placeholder="Select home iterations"
                        loading={homeIterations.isLoading}
                        disabled={!homeExperiment}
                        value={homeIterationIds}
                        onChange={setHomeIterationIds}
                        options={homeIterations.data?.map((i) => ({ label: i.name, value: i.id })) ?? []}
                        aria-label="Select home iterations"
                    />
                </Col>
            </Row>

            <Row gutter={[16, 16]} style={{ marginBottom: 24 }}>
                <Col span={24}>
                    <Typography.Text strong>Peer project</Typography.Text>
                </Col>
                <Col xs={24} sm={8}>
                    <Select
                        style={{ width: '100%' }}
                        placeholder="Select peer project"
                        loading={projects.isLoading}
                        value={peerProjectId}
                        onChange={(v) => { setPeerProjectId(v); setPeerExperiment(undefined); setPeerIterationIds([]); }}
                        options={peerProjectOptions.map((p) => ({ label: p.name, value: p.id }))}
                        aria-label="Select peer project"
                    />
                </Col>
                <Col xs={24} sm={8}>
                    <Select
                        style={{ width: '100%' }}
                        placeholder="Select peer experiment"
                        loading={peerExperiments.isLoading}
                        disabled={!peerProjectId}
                        value={peerExperiment}
                        onChange={(v) => { setPeerExperiment(v); setPeerIterationIds([]); }}
                        options={peerExperiments.data?.map((e) => ({ label: e.name, value: e.id })) ?? []}
                        aria-label="Select peer experiment"
                    />
                </Col>
                <Col xs={24} sm={8}>
                    <Select
                        mode="multiple"
                        style={{ width: '100%' }}
                        placeholder="Select peer iterations"
                        loading={peerIterations.isLoading}
                        disabled={!peerExperiment}
                        value={peerIterationIds}
                        onChange={setPeerIterationIds}
                        options={peerIterations.data?.map((i) => ({ label: i.name, value: i.id })) ?? []}
                        aria-label="Select peer iterations"
                    />
                </Col>
            </Row>

            {totalSelected === 1 && (
                <Alert
                    type="warning"
                    message="Select at least 2 iterations across home and peer projects"
                    style={{ marginBottom: 16 }}
                    showIcon
                />
            )}

            {isLoading && <Spin />}

            {metrics && metrics.length >= 2 && (
                <>
                    <Table
                        dataSource={metrics}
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
                                        {metrics.map((m, idx) => (
                                            <Radar
                                                key={m.iterationId}
                                                name={displayName(m)}
                                                dataKey={displayName(m)}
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
