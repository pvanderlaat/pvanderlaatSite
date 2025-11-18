import { makeDeleteRequest, makePostRequest } from '../callApi/Fetch';

// Small red delete button with a minus icon that sends a DELETE SQL request
export const AddButton = ({ onStart, endpoint, table, idField, idValue, onSuccess }) => {
    const handleAdd = async () => {
        if (onStart) {
            onStart();
        }
        const sqlQuery = `INSERT INTO experience (resume_id) VALUES (1);`;
        const result = await makePostRequest(endpoint, sqlQuery);
        if (onSuccess) {
            onSuccess(result);
        }
    };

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
            onMouseEnter={(e) => e.target.style.background = '#00ae23ff'}
            onMouseLeave={(e) => e.target.style.background = '#00bf26ff'}
            title="Add row"
        >
            +
        </button>
    );
};
