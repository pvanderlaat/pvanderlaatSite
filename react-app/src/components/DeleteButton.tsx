import { makePostRequest } from '../callApi/Fetch';
import GlobalData from '../globalData/GlobalData';

interface DeleteButtonProps {
    onStart?: () => void;
    endpoint: string;
    table: string;
    idField: string;
    idValue: string | number;
    idField2?: string;
    idValue2?: string | number;
    onSuccess?: (result: any) => void;
}

export const DeleteButton = ({ onStart, endpoint, table, idField, idValue, idField2, idValue2, onSuccess }: DeleteButtonProps) => {
    const handleDelete = async () => {
        if (onStart) onStart();

        const params: Record<string, unknown> = {
            operation: 'delete',
            table,
            idField,
            idValue,
            idField2,
            idValue2,
        };

        const result = await makePostRequest(endpoint, params);
        if (onSuccess) onSuccess(result);
    };

    if (!GlobalData.hasBearerToken()) return null;

    return (
        <button
            type="button"
            onClick={handleDelete}
            style={{
                background: '#ef4444',
                color: '#fff',
                width: '25px',
                height: '25px',
                position: 'absolute',
                paddingBottom: '10px',
                margin: '-15px 0px 0px -15px',
                borderRadius: '50%',
                zIndex: '10',
            }}
            onMouseEnter={(e) => { e.currentTarget.style.background = '#dc2626'; }}
            onMouseLeave={(e) => { e.currentTarget.style.background = '#ef4444'; }}
            title="Delete row"
        >
            -
        </button>
    );
};
