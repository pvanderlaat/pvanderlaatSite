import { useState } from 'react';
import { makePostRequest } from '../callApi/Fetch';
import GlobalData from '../globalData/GlobalData';

// Small green add button that requests an insert operation via structured params
export const AddButton = ({ onStart, endpoint, table, idField, idValue, onSuccess }) => {
    const handleAdd = async () => {
        if (onStart) {
            onStart();
        }

        const params = {
            operation: 'insert',
            table: table,
            idField: idField,
            idValue: idValue,
        };

        const result = await makePostRequest(endpoint, params);
        if (onSuccess) {
            onSuccess(result);
        }
    };

    if (!GlobalData.hasBearerToken()) {
        return null;
    }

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
