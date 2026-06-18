import React, { useState } from 'react';
import { Alert, Button, notification, Table, Upload } from 'antd';
import { UploadOutlined } from '@ant-design/icons';
import type { UploadProps } from 'antd';
import { useCsvImport } from '../hooks/useCsvImport';
import type { ImportResultResponse } from '../types/api';

export function sanitizeCsvCell(text: string): string {
    if (/^[=+\-@]/.test(text)) {
        return `'${text}`;
    }
    return text;
}

interface CsvUploadProps {
    onImportComplete?: (result: ImportResultResponse) => void;
}

const CsvUpload: React.FC<CsvUploadProps> = ({ onImportComplete }) => {
    const [lastResult, setLastResult] = useState<ImportResultResponse | null>(null);

    const mutation = useCsvImport({
        onSuccess: (result) => {
            setLastResult(result);
            onImportComplete?.(result);
        },
    });

    const customRequest: UploadProps['customRequest'] = ({ file, onSuccess, onError }) => {
        mutation.mutate(file as File, {
            onSuccess: (result) => onSuccess?.(result),
            onError: (err) => {
                notification.error({
                    message: 'Import failed',
                    description: err instanceof Error ? err.message : 'Unknown error',
                });
                onError?.(err as Error);
            },
        });
    };

    return (
        <div>
            <Upload
                accept=".csv"
                showUploadList={false}
                maxCount={1}
                disabled={mutation.isPending}
                customRequest={customRequest}
                beforeUpload={(file) => {
                    if (!file.name.toLowerCase().endsWith('.csv')) {
                        notification.error({ message: 'Please select a .csv file' });
                        return Upload.LIST_IGNORE;
                    }
                    return true;
                }}
            >
                <Button
                    icon={<UploadOutlined />}
                    loading={mutation.isPending}
                    disabled={mutation.isPending}
                >
                    Upload CSV
                </Button>
            </Upload>
            {lastResult && (
                <>
                    <Alert
                        type={lastResult.failedCount > 0 ? 'warning' : 'success'}
                        message={`Imported ${lastResult.importedCount} rows, ${lastResult.failedCount} failed`}
                        style={{ marginTop: 8 }}
                    />
                    {lastResult.errors.length > 0 && (
                        <Table
                            size="small"
                            pagination={false}
                            dataSource={lastResult.errors.map((error, index) => ({
                                ...error,
                                key: index,
                            }))}
                            columns={[
                                { title: 'Row', dataIndex: 'rowNumber', width: 60 },
                                { title: 'Field', dataIndex: 'field', render: (value: string | null) => value ?? '—' },
                                {
                                    title: 'Message',
                                    dataIndex: 'message',
                                    render: (value: string) => sanitizeCsvCell(value),
                                },
                            ]}
                            style={{ marginTop: 8 }}
                        />
                    )}
                </>
            )}
        </div>
    );
};

export default CsvUpload;
