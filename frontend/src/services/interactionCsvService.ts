import apiClient from './apiClient';
import type { CsvImportResponse, SuccessEnvelope } from '../types/api';

export async function uploadInteractionCsv(
    file: File,
    defaultProjectName: string
): Promise<CsvImportResponse> {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('defaultProjectName', defaultProjectName);

    const res = await apiClient.post<SuccessEnvelope<CsvImportResponse>>(
        '/llm-perf-analytics/interaction-csv/upload',
        formData,
        {
            headers: { 'Content-Type': 'multipart/form-data' },
        }
    );
    return res.data.data;
}

export async function downloadSampleCsv(): Promise<Blob> {
    const res = await apiClient.get('/llm-perf-analytics/interaction-csv/sample', {
        responseType: 'blob',
    });
    return res.data as Blob;
}
