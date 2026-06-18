import { render, screen, act } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import CsvUpload from './CsvUpload';
import type { ImportResultResponse } from '../types/api';

let capturedOnSuccess: ((result: ImportResultResponse) => void) | undefined;
let mockIsPending = false;

vi.mock('../hooks/useCsvImport', () => ({
    useCsvImport: (options?: { onSuccess?: (result: ImportResultResponse) => void }) => {
        capturedOnSuccess = options?.onSuccess;
        return {
            mutate: vi.fn(),
            isPending: mockIsPending,
        };
    },
}));

function renderCsvUpload() {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    return render(
        <QueryClientProvider client={qc}>
            <CsvUpload />
        </QueryClientProvider>
    );
}

describe('CsvUpload', () => {
    beforeEach(() => {
        mockIsPending = false;
        capturedOnSuccess = undefined;
    });

    it('renders Upload CSV button', () => {
        renderCsvUpload();
        expect(screen.getByRole('button', { name: /upload csv/i })).toBeTruthy();
    });

    it('shows result summary after successful import', async () => {
        renderCsvUpload();
        await act(async () => {
            capturedOnSuccess?.({
                importedCount: 2,
                failedCount: 1,
                errors: [{ rowNumber: 3, field: 'model', message: 'required' }],
            });
        });
        expect(screen.getByText(/Imported 2 rows, 1 failed/)).toBeTruthy();
        expect(screen.getByText('3')).toBeTruthy();
        expect(screen.getByText('model')).toBeTruthy();
        expect(screen.getByText('required')).toBeTruthy();
    });

    it('disables upload while pending', () => {
        mockIsPending = true;
        renderCsvUpload();
        expect(screen.getByRole('button', { name: /upload csv/i })).toHaveProperty('disabled', true);
    });
});
