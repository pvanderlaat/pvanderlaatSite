import React, { useState, useEffect } from 'react';
import GlobalData from '../globalData/GlobalData';
import { useLocation } from 'react-router-dom';
import { makePostRequest } from '../callApi/Fetch';

interface EditFieldWrapperProps {
    startCallback: () => void;
    endpoint: string;
    html: React.ReactElement;
    table: string;
    idField: string;
    idValue: string | number;
    idField2?: string;
    idValue2?: string | number;
    field: string;
    fieldText: string;
    endCallback: (newData: any) => void;
    adminOnly?: boolean;
    richText?: boolean;
}

export const EditFieldWrapper = ({
    startCallback, endpoint, html, table, idField, idValue, idField2, idValue2,
    field, fieldText, endCallback, adminOnly = false, richText = false
}: EditFieldWrapperProps) => {
    const [open, setOpen] = useState(false);
    const [formValue, setFormValue] = useState(fieldText);
    const [hasBearerToken, setHasBearerToken] = useState(GlobalData.hasBearerToken());
    const location = useLocation();

    useEffect(() => {
        setHasBearerToken(GlobalData.hasBearerToken());
    }, [location]);

    if (adminOnly && !hasBearerToken) return null;

    const handleOpen = () => setOpen(true);
    const handleClose = () => setOpen(false);
    const handleChange = (e: React.ChangeEvent<HTMLTextAreaElement>) => setFormValue(e.target.value);
    const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        startCallback();

        const params: Record<string, unknown> = {
            operation: 'update',
            table,
            idField,
            idValue,
            field,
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
        return renderRichHtmlString(html);
    }

    const content = (): React.ReactNode => {
        const children = (html.props as any).children as string | null | undefined;
        if (children === null || children === undefined || children.trim() === '') {
            return (
                <div style={{ background: '#222', color: '#bbb', fontStyle: 'italic', animation: 'flashGray 2s infinite' }}>
                    Empty {field}
                    <style>{`
                        @keyframes flashGray {
                            0% { opacity: 1; }
                            50% { opacity: 0.4; }
                            100% { opacity: 0.9; }
                        }
                    `}</style>
                </div>
            );
        }
        return renderRichHtmlString(html);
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

    function createElement(tag: string, children: React.ReactNode[]): React.ReactElement {
        switch (tag) {
            case 'a':
                return <a className='underline text-blue-300 hover:text-blue-600' href={'https://' + children} target="_blank" rel="noreferrer">{children}</a>;
            case 'li':
                return <div className='pl-10'><li className='text-left'>{children}</li></div>;
            case 'b':
                return <p className='font-bold mx-1'>{children}</p>;
            case 'i':
                return <p className='italic mx-1'>{children}</p>;
            case 'div':
            default:
                return <div className='flex text-left max-w-xl text-lg text-gray-300 leading-relaxed text-center'>{children}</div>;
        }
    }

    function renderRichHtmlString(htmlElement: React.ReactElement): React.ReactElement {
        if (richText === false) {
            return htmlElement;
        }
        const htmlString = (htmlElement.props as any).children as string;

        interface ParseResult {
            content: React.ReactNode[];
            endIndex: number;
            tag?: string;
        }

        function parse(str: string, startIndex: number = 0): ParseResult {
            const content: React.ReactNode[] = [];
            let i = startIndex;

            while (i < str.length) {
                if (str[i] === '<') {
                    let j = i;
                    while (j < str.length && str[j] !== '>') j++;
                    const tag = str.slice(i + 1, j);

                    if (tag[0] === '/') {
                        return { content, endIndex: j + 1, tag: tag.slice(1) };
                    } else {
                        const result = parse(str, j + 1);
                        const element = createElement(tag, result.content);
                        content.push(element);
                        i = result.endIndex;
                    }
                } else {
                    let textEnd = i;
                    while (textEnd < str.length && str[textEnd] !== '<') textEnd++;
                    content.push(str.slice(i, textEnd));
                    i = textEnd;
                }
            }

            return { content, endIndex: i };
        }

        const result = parse(htmlString);
        return <div>{result.content.length === 1 ? result.content[0] : result.content}</div>;
    }
};
