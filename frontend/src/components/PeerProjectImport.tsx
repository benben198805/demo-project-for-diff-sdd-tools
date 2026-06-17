import React, { useState } from 'react';
import { Alert, Button, Upload, notification } from 'antd';
import { DownloadOutlined, UploadOutlined } from '@ant-design/icons';
import type { UploadFile } from 'antd/es/upload/interface';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { downloadImportTemplate, importPeerProject } from '../services/peerProjectService';
import { useProjectContext } from '../context/ProjectContext';
import type { PeerProjectImportResponse } from '../types/api';

const PeerProjectImport: React.FC = () => {
    const { selectedProjectId } = useProjectContext();
    const queryClient = useQueryClient();
    const [fileList, setFileList] = useState<UploadFile[]>([]);
    const [lastResult, setLastResult] = useState<PeerProjectImportResponse | null>(null);

    const importMutation = useMutation({
        mutationFn: (file: File) => importPeerProject(file, selectedProjectId),
        onSuccess: (data) => {
            setLastResult(data);
            const homeMsg = data.homeProjectRowsImported > 0
                ? ` (${data.homeProjectRowsImported} merged into home project)`
                : '';
            notification.success({
                message: 'Import complete',
                description: `Imported ${data.rowsImported} of ${data.rowsTotal} rows${homeMsg}.`,
            });
            queryClient.invalidateQueries();
            setFileList([]);
        },
        onError: (err: Error) => {
            notification.error({ message: 'Import failed', description: err.message });
        },
    });

    const handleDownloadTemplate = async () => {
        try {
            await downloadImportTemplate();
        } catch {
            notification.error({ message: 'Failed to download template' });
        }
    };

    return (
        <div style={{ marginBottom: 24 }}>
            <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center' }}>
                <Upload
                    accept=".csv"
                    maxCount={1}
                    fileList={fileList}
                    beforeUpload={(file) => {
                        setFileList([file as UploadFile]);
                        importMutation.mutate(file);
                        return false;
                    }}
                    onRemove={() => setFileList([])}
                >
                    <Button icon={<UploadOutlined />} loading={importMutation.isPending}>
                        Import peer project (CSV)
                    </Button>
                </Upload>
                <Button icon={<DownloadOutlined />} onClick={handleDownloadTemplate}>
                    Download import template
                </Button>
            </div>

            {lastResult && lastResult.rowsFailed > 0 && (
                <Alert
                    type="warning"
                    showIcon
                    style={{ marginTop: 12 }}
                    message={`${lastResult.rowsFailed} row(s) failed`}
                    description={
                        <ul style={{ margin: 0, paddingLeft: 20 }}>
                            {lastResult.errors.map((e) => (
                                <li key={`${e.row}-${e.message}`}>Row {e.row}: {e.message}</li>
                            ))}
                        </ul>
                    }
                />
            )}
        </div>
    );
};

export default PeerProjectImport;
