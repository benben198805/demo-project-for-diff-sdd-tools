import React, { useState } from 'react';
import {
    Alert,
    Button,
    Input,
    Modal,
    Spin,
    Table,
    Typography,
    Upload,
    message,
} from 'antd';
import type { UploadFile } from 'antd/es/upload/interface';
import { InboxOutlined, DownloadOutlined } from '@ant-design/icons';
import { Link } from 'react-router-dom';
import type { CsvImportResponse } from '../../types/api';
import { downloadSampleCsv, uploadInteractionCsv } from '../../services/interactionCsvService';

const { Dragger } = Upload;
const { Text } = Typography;

interface CsvUploadModalProps {
    open: boolean;
    onClose: () => void;
    onSuccess?: (response: CsvImportResponse) => void;
}

const CsvUploadModal: React.FC<CsvUploadModalProps> = ({ open, onClose, onSuccess }) => {
    const [defaultProjectName, setDefaultProjectName] = useState('');
    const [fileList, setFileList] = useState<UploadFile[]>([]);
    const [uploading, setUploading] = useState(false);
    const [result, setResult] = useState<CsvImportResponse | null>(null);

    const resetState = () => {
        setFileList([]);
        setDefaultProjectName('');
        setUploading(false);
        setResult(null);
    };

    const handleClose = () => {
        resetState();
        onClose();
    };

    const beforeUpload = (file: File) => {
        if (!file.name.toLowerCase().endsWith('.csv')) {
            message.error('Only .csv files are accepted');
            return Upload.LIST_IGNORE;
        }
        setFileList([{ uid: file.name, name: file.name, status: 'done', originFileObj: file } as UploadFile]);
        setResult(null);
        return false;
    };

    const handleUpload = async () => {
        const file = fileList[0]?.originFileObj;
        if (!file) {
            message.error('Please select a CSV file');
            return;
        }
        if (!defaultProjectName.trim() && !result) {
            // defaultProjectName optional if rows include project_name; still allow upload
        }

        setUploading(true);
        try {
            const response = await uploadInteractionCsv(file, defaultProjectName.trim());
            setResult(response);
            onSuccess?.(response);
            if (response.importedRows > 0) {
                message.success(`Imported ${response.importedRows} row(s)`);
            } else {
                message.warning('No rows were imported');
            }
        } catch (err) {
            message.error(err instanceof Error ? err.message : 'Upload failed');
        } finally {
            setUploading(false);
        }
    };

    const handleDownloadSample = async () => {
        try {
            const blob = await downloadSampleCsv();
            const url = URL.createObjectURL(blob);
            const anchor = document.createElement('a');
            anchor.href = url;
            anchor.download = 'llm-interaction-import-sample.csv';
            anchor.click();
            URL.revokeObjectURL(url);
        } catch {
            message.error('Failed to download sample CSV');
        }
    };

    const errorColumns = [
        { title: 'Row', dataIndex: 'rowNumber', key: 'rowNumber', width: 72 },
        { title: 'Field', dataIndex: 'field', key: 'field', render: (v: string | null) => v ?? '-' },
        { title: 'Message', dataIndex: 'message', key: 'message' },
    ];

    return (
        <Modal
            title="Upload CSV"
            open={open}
            onCancel={handleClose}
            footer={[
                <Button key="sample" icon={<DownloadOutlined />} onClick={handleDownloadSample}>
                    Download Sample CSV
                </Button>,
                <Button key="cancel" onClick={handleClose} disabled={uploading}>
                    Close
                </Button>,
                <Button
                    key="upload"
                    type="primary"
                    onClick={handleUpload}
                    loading={uploading}
                    disabled={uploading || fileList.length === 0}
                >
                    Upload
                </Button>,
            ]}
            destroyOnClose
            aria-labelledby="csv-upload-modal-title"
        >
            <Spin spinning={uploading} tip="Uploading and importing…">
                <Input
                    placeholder="Default project name (optional if CSV has project_name column)"
                    value={defaultProjectName}
                    onChange={(e) => setDefaultProjectName(e.target.value)}
                    style={{ marginBottom: 16 }}
                    aria-label="Default project name"
                    disabled={uploading}
                />

                <Dragger
                    accept=".csv"
                    fileList={fileList}
                    beforeUpload={beforeUpload}
                    onRemove={() => setFileList([])}
                    maxCount={1}
                    disabled={uploading}
                    aria-label="CSV file upload"
                >
                    <p className="ant-upload-drag-icon">
                        <InboxOutlined />
                    </p>
                    <p className="ant-upload-text">Click or drag a CSV file here</p>
                    <p className="ant-upload-hint">UTF-8 comma-delimited .csv only (max 10 MB, 5,000 rows)</p>
                </Dragger>

                {result && (
                    <div style={{ marginTop: 16 }}>
                        <Alert
                            type={result.skippedRows > 0 ? 'warning' : 'success'}
                            showIcon
                            message={`Imported ${result.importedRows} of ${result.totalRows} row(s)`}
                            description={
                                <div>
                                    {Object.entries(result.projectCounts).map(([project, count]) => (
                                        <div key={project}>
                                            <Text strong>{project}</Text>: {count} row(s)
                                        </div>
                                    ))}
                                    <div style={{ marginTop: 8 }}>
                                        <Link to="/">View dashboard</Link>
                                        {' · '}
                                        <Link to="/comparison">Open comparison</Link>
                                    </div>
                                </div>
                            }
                            style={{ marginBottom: 16 }}
                        />

                        {result.errors.length > 0 && (
                            <Table
                                size="small"
                                dataSource={result.errors}
                                columns={errorColumns}
                                rowKey={(row) => `${row.rowNumber}-${row.field ?? 'row'}`}
                                pagination={{ pageSize: 5 }}
                                title={() => 'Row-level errors'}
                            />
                        )}
                    </div>
                )}
            </Spin>
        </Modal>
    );
};

export default CsvUploadModal;
