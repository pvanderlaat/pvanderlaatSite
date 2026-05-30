import { makePostRequest } from '../callApi/Fetch';
import GlobalData from '../globalData/GlobalData';

interface AddButtonProps {
    onStart?: () => void;
    endpoint: string;
    table: string;
    idField?: string;
    idValue?: string | number | null;
    onSuccess?: (result: any) => void;
}

export const AddButton = ({ onStart, endpoint, table, idField, idValue, onSuccess }: AddButtonProps) => {
    const handleAdd = async () => {
        if (onStart) onStart();

        const params: Record<string, unknown> = {
            operation: 'insert',
            table,
            idField,
            idValue,
        };

        const result = await makePostRequest(endpoint, params);
        if (onSuccess) onSuccess(result);
    };

    if (!GlobalData.hasBearerToken()) return null;

    return (
        <button
            type="button"
            onClick={handleAdd}
            style={{
                background: '#00bf26ff',
                color: '#fff',
                width: '25px',
                height: '25px',
                borderRadius: '50%',
            }}
            onMouseEnter={(e) => { e.currentTarget.style.background = '#00ae23ff'; }}
            onMouseLeave={(e) => { e.currentTarget.style.background = '#00bf26ff'; }}
            title="Add row"
        >
            +
        </button>
    );
};
