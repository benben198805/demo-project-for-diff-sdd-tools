import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import axe from 'axe-core';
import CsvUploadModal from './CsvUploadModal';

vi.mock('../../services/interactionCsvService', () => ({
    uploadInteractionCsv: vi.fn(),
    downloadSampleCsv: vi.fn(),
}));

import { uploadInteractionCsv, downloadSampleCsv } from '../../services/interactionCsvService';

const mockUpload = vi.mocked(uploadInteractionCsv);
const mockDownload = vi.mocked(downloadSampleCsv);

function renderModal(open = true) {
    const onClose = vi.fn();
    const onSuccess = vi.fn();
    render(
        <MemoryRouter>
            <CsvUploadModal open={open} onClose={onClose} onSuccess={onSuccess} />
        </MemoryRouter>
    );
    return { onClose, onSuccess };
}

describe('CsvUploadModal', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        mockDownload.mockResolvedValue(new Blob(['header'], { type: 'text/csv' }));
    });

    it('renders upload controls', () => {
        renderModal();
        expect(screen.getByText('Upload CSV')).toBeTruthy();
        expect(screen.getByLabelText('Default project name')).toBeTruthy();
        expect(screen.getByLabelText('CSV file upload')).toBeTruthy();
    });

    it('download sample triggers download request', async () => {
        renderModal();
        await userEvent.click(screen.getByRole('button', { name: /download sample csv/i }));
        await waitFor(() => expect(mockDownload).toHaveBeenCalled());
    });

    it('shows loading state and disables upload while in progress', async () => {
        mockUpload.mockImplementation(
            () => new Promise((resolve) => setTimeout(() => resolve({
                fileName: 'test.csv',
                totalRows: 1,
                importedRows: 1,
                skippedRows: 0,
                projectCounts: { 'My Project': 1 },
                errors: [],
            }), 100))
        );

        renderModal();
        const fileInput = document.querySelector('input[type="file"]') as HTMLInputElement;
        const file = new File(['experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at\n'], 'test.csv', { type: 'text/csv' });
        await userEvent.upload(fileInput, file);

        const uploadBtn = screen.getByRole('button', { name: /^upload$/i });
        await userEvent.click(uploadBtn);

        expect((uploadBtn as HTMLButtonElement).disabled).toBe(true);
        await waitFor(() => expect(mockUpload).toHaveBeenCalled());
    });

    it('renders error report table after partial failure', async () => {
        mockUpload.mockResolvedValue({
            fileName: 'test.csv',
            totalRows: 2,
            importedRows: 1,
            skippedRows: 1,
            projectCounts: { 'My Project': 1 },
            errors: [{ rowNumber: 2, field: 'tokens_in', message: 'tokens_in must be a non-negative integer' }],
        });

        renderModal();
        const fileInput = document.querySelector('input[type="file"]') as HTMLInputElement;
        const file = new File(['x'], 'test.csv', { type: 'text/csv' });
        await userEvent.upload(fileInput, file);
        await userEvent.click(screen.getByRole('button', { name: /^upload$/i }));

        expect(await screen.findByText('Row-level errors')).toBeTruthy();
        expect(screen.getByText('tokens_in must be a non-negative integer')).toBeTruthy();
    });

    it('beforeUpload rejects non-csv files', async () => {
        renderModal();
        const fileInput = document.querySelector('input[type="file"]') as HTMLInputElement;
        const file = new File(['data'], 'report.xlsx', {
            type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
        });
        await userEvent.upload(fileInput, file);
        expect(screen.queryByText('report.xlsx')).toBeNull();
    });

    it('has no axe accessibility violations', async () => {
        const { container } = render(
            <MemoryRouter>
                <CsvUploadModal open onClose={vi.fn()} />
            </MemoryRouter>
        );
        const results = await axe.run(container);
        expect(results.violations).toEqual([]);
    });
});
