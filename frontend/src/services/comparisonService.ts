import apiClient from './apiClient';
import type { IterationMetrics, IterationOptionResponse, SuccessEnvelope } from '../types/api';

export async function fetchComparison(iterationIds: string[]): Promise<IterationMetrics[]> {
    const params = new URLSearchParams();
    iterationIds.forEach((id) => params.append('iterationIds', id));
    const res = await apiClient.get<SuccessEnvelope<IterationMetrics[]>>(
        `/comparison?${params.toString()}`
    );
    return res.data.data;
}

export async function fetchIterationCatalog(): Promise<IterationOptionResponse[]> {
    const res = await apiClient.get<SuccessEnvelope<IterationOptionResponse[]>>(
        '/llm-perf-analytics/comparison/iteration-catalog'
    );
    return res.data.data;
}
