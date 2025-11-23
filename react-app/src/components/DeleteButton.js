import { useState } from 'react';
import { makePostRequest } from '../callApi/Fetch';
import GlobalData from '../globalData/GlobalData';

// Small red delete button with a minus icon that requests delete via structured params
export const DeleteButton = ({ onStart, endpoint, table, idField, idValue, idField2, idValue2, onSuccess }) => {
    const handleDelete = async () => {
        if (onStart) {
            onStart();
        }
        const params = {
            operation: 'delete',
            table: table,
            idField: idField,
            idValue: idValue,
            idField2: idField2,
            idValue2: idValue2,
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
            onMouseEnter={(e) => e.target.style.background = '#dc2626'}
            onMouseLeave={(e) => e.target.style.background = '#ef4444'}
            title="Delete row"
        >
            -
        </button>
    );
};
