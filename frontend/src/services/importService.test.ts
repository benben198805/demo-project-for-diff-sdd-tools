import { describe, it, expect, vi, beforeEach } from 'vitest';
import apiClient from './apiClient';
import { downloadSampleCsv, triggerSampleDownload, uploadCsv } from './importService';

vi.mock('./apiClient', () => ({
    default: {
        post: vi.fn(),
        get: vi.fn(),
    },
}));

describe('importService', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('uploadCsv sends multipart post to /import/csv', async () => {
        vi.mocked(apiClient.post).mockResolvedValue({
            data: {
                data: { importedCount: 1, failedCount: 0, errors: [] },
                timestamp: '2026-06-18T00:00:00Z',
            },
        } as never);

        const file = new File(['header\nrow'], 'test.csv', { type: 'text/csv' });
        const result = await uploadCsv(file);

        expect(apiClient.post).toHaveBeenCalledWith(
            '/import/csv',
            expect.any(FormData),
            { headers: { 'Content-Type': 'multipart/form-data' } }
        );
        expect(result.importedCount).toBe(1);
    });

    it('downloadSampleCsv requests blob from sample endpoint', async () => {
        const blob = new Blob(['sample'], { type: 'text/csv' });
        vi.mocked(apiClient.get).mockResolvedValue({ data: blob } as never);

        const result = await downloadSampleCsv();

        expect(apiClient.get).toHaveBeenCalledWith('/import/sample.csv', { responseType: 'blob' });
        expect(result).toBe(blob);
    });

    it('triggerSampleDownload creates anchor click', () => {
        const blob = new Blob(['sample'], { type: 'text/csv' });
        const click = vi.fn();
        const createElement = vi.spyOn(document, 'createElement').mockReturnValue({
            click,
            download: '',
            href: '',
        } as unknown as HTMLAnchorElement);
        const createObjectURL = vi.fn().mockReturnValue('blob:mock');
        const revokeObjectURL = vi.fn();
        vi.stubGlobal('URL', {
            createObjectURL,
            revokeObjectURL,
        });

        triggerSampleDownload(blob);

        expect(createObjectURL).toHaveBeenCalledWith(blob);
        expect(click).toHaveBeenCalled();
        expect(revokeObjectURL).toHaveBeenCalledWith('blob:mock');

        createElement.mockRestore();
        vi.unstubAllGlobals();
    });
});
