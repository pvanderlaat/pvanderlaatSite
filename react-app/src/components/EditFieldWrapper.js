import { useState, useEffect } from 'react';
import GlobalData from '../globalData/GlobalData';
import { useLocation } from 'react-router-dom';
import { makePostRequest } from '../callApi/Fetch';

// Unstyled button that wraps children and shows a dialog with a form on click to update the field.
export const EditFieldWrapper = ({ startCallback, endpoint, html, table, idField, idValue, idField2, idValue2, field, fieldText, endCallback, adminOnly = false }) => {
    const [open, setOpen] = useState(false);
    const [formValue, setFormValue] = useState(fieldText);

    const [hasBearerToken, setHasBearerToken] = useState(GlobalData.hasBearerToken());
    const location = useLocation();
    useEffect(() => {
        setHasBearerToken(GlobalData.hasBearerToken());
    }, [location]);

    // If adminOnly is true and user is not authenticated, hide the field completely
    if (adminOnly && !hasBearerToken) {
        return null;
    }

    const handleOpen = () => setOpen(true);
    const handleClose = () => setOpen(false);
    const handleChange = (e) => setFormValue(e.target.value);
    const handleSubmit = async (e) => {
        e.preventDefault();
        startCallback();

        const params = {
            operation: 'update',
            table: table,
            idField: idField,
            idValue: idValue,
            field: field,
            value: formValue,
        };
        if (idField2 && idValue2) {
            params.idField2 = idField2;
            params.idValue2 = idValue2;
        }

        const newData = await makePostRequest(endpoint, params);

        endCallback(newData);
        handleClose();
    };
    
    if (!hasBearerToken) {
        return html;
    }

    const content = () => {
        if (html.props.children === null || html.props.children === undefined || html.props.children.trim() === '') {
            return (
                <div
                    style={{
                        background: '#222',
                        color: '#bbb',
                        fontStyle: 'italic',
                        animation: 'flashGray 2s infinite',
                    }}
                >
                    Empty {field}
                    <style>
                        {`
                @keyframes flashGray {
                    0% { opacity: 1; }
                    50% { opacity: 0.4; }
                    100% { opacity: 0.9; }
                }
                `}
                    </style>
                </div>
            );
        }
        return html;
    };

    return (
        <div>
            <button type="button" style={{ textAlign: 'left' }} onClick={handleOpen}>
                {content()}
            </button>
            {open && (
                <div style={{ position: 'fixed', top: 0, left: 0, width: '100vw', height: '100vh', background: 'rgba(0,0,0,0.7)', zIndex: 1000, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                    <div style={{ background: '#222', padding: '2rem', borderRadius: '1rem', width: '80vw', height: '80vh', boxShadow: '0 0 20px #000' }}>
                        <form onSubmit={handleSubmit}>
                            <label htmlFor="summary-edit" style={{ color: '#fff', fontWeight: 'bold', marginBottom: '1rem', display: 'block' }}>Edit {table}.{field}</label>
                            <textarea id="summary-edit" value={formValue} onChange={handleChange} rows={6} style={{ width: '100%', marginBottom: '1rem', borderRadius: '0.5rem', border: '1px solid #444', padding: '0.5rem', background: '#333', color: '#fff' }} />
                            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '1rem' }}>
                                <button type="button" onClick={handleClose} style={{ background: '#444', color: '#fff', border: 'none', borderRadius: '0.5rem', padding: '0.5rem 1rem' }}>Cancel</button>
                                <button type="submit" style={{ background: '#14b8a6', color: '#fff', border: 'none', borderRadius: '0.5rem', padding: '0.5rem 1rem' }}>Submit</button>
                            </div>
                        </form>
                    </div>
                </div>
            )}
        </div>
    );
};
