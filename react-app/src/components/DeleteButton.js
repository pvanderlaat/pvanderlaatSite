import { makeDeleteRequest } from '../callApi/Fetch';

// Small red delete button with a minus icon that sends a DELETE SQL request
export const DeleteButton = ({ onStart, endpoint, table, idField, idValue, onSuccess }) => {
    const handleDelete = async () => {
        if (onStart) {
            onStart();
        }
        const sqlQuery = `DELETE FROM ${table} WHERE ${idField} = ${idValue};`;
        const result = await makeDeleteRequest(endpoint, sqlQuery);
        if (onSuccess) {
            onSuccess(result);
        }
    };

    return (
        <button
            type="button"
            onClick={handleDelete}
            style={{
                background: '#ef4444',
                color: '#fff',
                border: 'none',
                cursor: 'pointer',
                alignItems: 'center',
                justifyContent: 'center',
                width: '20px',
                height: '20px',
                borderRadius: '50%',
                position: 'sticky',
            }}
            onMouseEnter={(e) => e.target.style.background = '#dc2626'}
            onMouseLeave={(e) => e.target.style.background = '#ef4444'}
            title="Delete row"
        >
            -
        </button>
    );
};
