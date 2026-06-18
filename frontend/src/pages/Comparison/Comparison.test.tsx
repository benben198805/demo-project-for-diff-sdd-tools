import { render, screen } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import Comparison from './Comparison';

const mockMetrics = [
    {
        iterationId: 'aaaa-bbbb-cccc-dddd-eeee',
        iterationName: 'v1',
        avgLatencyMs: 200,
        avgTokensIn: 100,
        avgTokensOut: 50,
        avgTotalTokens: 150,
        toolCallRate: 2.0,
        avgEstimatedCost: '0.01',
        interactionCount: 5,
    },
    {
        iterationId: 'ffff-0000-1111-2222-3333',
        iterationName: 'v1',
        avgLatencyMs: 400,
        avgTokensIn: 200,
        avgTokensOut: 100,
        avgTotalTokens: 300,
        toolCallRate: 3.5,
        avgEstimatedCost: '0.02',
        interactionCount: 8,
    },
];

vi.mock('../../services/apiClient', () => ({
    default: {
        get: vi.fn().mockResolvedValue({
            data: { data: { content: [] } },
        }),
    },
    unwrap: (res: { data: { data: { content: unknown[] } } }) => res.data.data,
}));

vi.mock('../../hooks/useComparison', () => ({
    useComparison: vi.fn(() => ({
        data: mockMetrics,
        isLoading: false,
    })),
}));

function renderComparison() {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    return render(
        <QueryClientProvider client={qc}>
            <Comparison />
        </QueryClientProvider>
    );
}

describe('Comparison', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('renders heading', () => {
        renderComparison();
        expect(screen.getByRole('heading', { name: /iteration comparison/i })).toBeTruthy();
    });

    it('renders project/experiment/iteration selects and add button', () => {
        renderComparison();
        expect(screen.getAllByLabelText(/select project/i).length).toBeGreaterThan(0);
        expect(screen.getAllByLabelText(/select experiment/i).length).toBeGreaterThan(0);
        expect(screen.getAllByLabelText(/select iterations/i).length).toBeGreaterThan(0);
        expect(screen.getByRole('button', { name: /add to comparison/i })).toBeTruthy();
    });

    it('renders comparison charts when useComparison returns two metrics', () => {
        renderComparison();
        expect(screen.getByText(/latency & tokens comparison/i)).toBeTruthy();
        expect(screen.getByText(/multi-metric radar/i)).toBeTruthy();
        expect(screen.getByText(/avg latency \(ms\)/i)).toBeTruthy();
    });
});
