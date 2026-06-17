import apiClient from './apiClient';
import type { CrossProjectIterationMetrics, IterationMetrics, SuccessEnvelope } from '../types/api';

export async function fetchComparison(iterationIds: string[]): Promise<IterationMetrics[]> {
    const params = new URLSearchParams();
    iterationIds.forEach((id) => params.append('iterationIds', id));
    const res = await apiClient.get<SuccessEnvelope<IterationMetrics[]>>(
        `/comparison?${params.toString()}`
    );
    return res.data.data;
}

export async function fetchCrossProjectComparison(
    homeIterationIds: string[],
    peerIterationIds: string[]
): Promise<CrossProjectIterationMetrics[]> {
    const params = new URLSearchParams();
    homeIterationIds.forEach((id) => params.append('homeIterationIds', id));
    peerIterationIds.forEach((id) => params.append('peerIterationIds', id));
    const res = await apiClient.get<SuccessEnvelope<CrossProjectIterationMetrics[]>>(
        `/cross-project-comparison?${params.toString()}`
    );
    return res.data.data;
}
