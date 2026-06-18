import { useMutation } from '@tanstack/react-query';
import { uploadCsv } from '../services/importService';
import type { ImportResultResponse } from '../types/api';

export function useCsvImport(options?: { onSuccess?: (result: ImportResultResponse) => void }) {
    return useMutation({
        mutationFn: (file: File) => uploadCsv(file),
        onSuccess: options?.onSuccess,
    });
}
