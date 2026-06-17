import apiClient from './apiClient';
import type {
    SuccessEnvelope,
    InteractionSummaryResponse,
    InteractionDetailResponse,
    PagedResponse,
} from '../types/api';

export interface InteractionFilterState {
    model?: string;
    experimentId?: string;
    iterationId?: string;
    projectId?: string;
    from?: string;
    to?: string;
    minLatencyMs?: number;
    maxLatencyMs?: number;
    page?: number;
    size?: number;
    sort?: string;
}

function buildParams(params: InteractionFilterState): Record<string, string | number> {
    const query: Record<string, string | number> = {};
    if (params.projectId) query.projectId = params.projectId;
    if (params.model) query.model = params.model;
    if (params.experimentId) query.experimentId = params.experimentId;
    if (params.iterationId) query.iterationId = params.iterationId;
    if (params.from) query.from = params.from;
    if (params.to) query.to = params.to;
    if (params.minLatencyMs != null) query.minLatencyMs = params.minLatencyMs;
    if (params.maxLatencyMs != null) query.maxLatencyMs = params.maxLatencyMs;
    if (params.page != null) query.page = params.page;
    if (params.size != null) query.size = params.size;
    if (params.sort) query.sort = params.sort;
    return query;
}

export async function listInteractions(
    params: InteractionFilterState
): Promise<PagedResponse<InteractionSummaryResponse>> {
    const res = await apiClient.get<SuccessEnvelope<PagedResponse<InteractionSummaryResponse>>>(
        '/interactions',
        { params: buildParams(params) }
    );
    return res.data.data;
}

export async function getInteraction(id: string): Promise<InteractionDetailResponse> {
    const res = await apiClient.get<SuccessEnvelope<InteractionDetailResponse>>(
        `/interactions/${id}`
    );
    return res.data.data;
}
