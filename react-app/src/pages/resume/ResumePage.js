import React, { useState, useEffect } from 'react';
import { Home as HomeIcon, FileText, Briefcase, ChevronLeft } from 'lucide-react';
import { BrowserRouter, Routes, Route, Link, useParams } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest, makePostRequest } from '../../callApi/Fetch';

// Unstyled button that wraps children and shows a dialog with a form on click to update the field.
const EditFieldWrapper = ({ startCallback, html, table, id, field, fieldText, endCallback }) => {
    const [open, setOpen] = useState(false);
    const [formValue, setFormValue] = useState(fieldText);

    const handleOpen = () => setOpen(true);
    const handleClose = () => setOpen(false);
    const handleChange = (e) => setFormValue(e.target.value);
    const handleSubmit = async (e) => {
        e.preventDefault();
        startCallback();
        
        const sqlQuery = `UPDATE ${table} SET ${field} = '${formValue}' WHERE ${id};`
        const newData = await makePostRequest("resume", sqlQuery);

        endCallback(newData);
        handleClose();
    };

    return (
        <>
            <button type="button" style={{ textAlign: 'left' }} onClick={handleOpen}>
                {html}
            </button>
            {open && (
                <div style={{ position: 'fixed', top: 0, left: 0, width: '100vw', height: '100vh', background: 'rgba(0,0,0,0.7)', zIndex: 1000, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                    <div style={{ background: '#222', padding: '2rem', borderRadius: '1rem', width: '80vw', height: '80vh', boxShadow: '0 0 20px #000' }}>
                        <form onSubmit={handleSubmit}>
                            <label htmlFor="summary-edit" style={{ color: '#fff', fontWeight: 'bold', marginBottom: '1rem', display: 'block' }}>Edit Summary</label>
                            <textarea id="summary-edit" value={formValue} onChange={handleChange} rows={6} style={{ width: '100%', marginBottom: '1rem', borderRadius: '0.5rem', border: '1px solid #444', padding: '0.5rem', background: '#333', color: '#fff' }} />
                            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '1rem' }}>
                                <button type="button" onClick={handleClose} style={{ background: '#444', color: '#fff', border: 'none', borderRadius: '0.5rem', padding: '0.5rem 1rem' }}>Cancel</button>
                                <button type="submit" style={{ background: '#14b8a6', color: '#fff', border: 'none', borderRadius: '0.5rem', padding: '0.5rem 1rem' }}>Submit</button>
                            </div>
                        </form>
                    </div>
                </div>
            )}
        </>
    );
};


const LoadingMask = () => (
    <div className="flex justify-center items-center h-screen bg-gray-900 transition-opacity duration-5000 ease-in-out">
        <div className="animate-spin rounded-full h-32 w-32 border-t-4 border-b-4 border-teal-500"></div>
    </div>
);


// Component for the Resume page.
export const ResumePage = () => {
    const [resumeData, setResumeData] = useState(GlobalData.getFromGlobalData("resume"));
    const [isLoading, setIsLoading] = useState(!resumeData);

    async function makeCallToServer(callback) {
        setIsLoading(true);
        const newResumeData = await callback();
        setResumeData(newResumeData);
        setIsLoading(false);
        return newResumeData;
    }

    async function fetchResumeDataFromServer() {
        const newResumeData = await makeCallToServer(() => makeGetRequest("resume"));
        return newResumeData;
    }

    useEffect(() => { if (!resumeData) fetchResumeDataFromServer() }, []);

    if (isLoading) {
        return <LoadingMask />;
    } else if (resumeData) {
        return (
            <div>
                <div className="max-w-[90vw] mx-auto p-6 md:p-8 lg:p-10 bg-gray-800 rounded-xl shadow-2xl mt-24 mb-10">
                    <h2 className="text-4xl font-bold text-white mb-6 border-b-2 border-teal-500 pb-2">Resume</h2>
                    <div className="mb-8">
                        <h3 className="text-2xl font-semibold text-teal-400 mb-2">Summary</h3>
                        <EditFieldWrapper
                            startCallback={() => {
                                setIsLoading(true);
                            }}
                            html={<p className="text-gray-300 leading-relaxed">{resumeData.summary}</p>}
                            table="resume"
                            id="resume_id = 1"
                            field="summary"
                            fieldText={resumeData.summary}
                            endCallback={(newResumeData) => {
                                setResumeData(newResumeData);
                                setIsLoading(false);
                            }}
                        />
                    </div>
                    <div className="mb-8">
                        <h3 className="text-2xl font-semibold text-teal-400 mb-4">Experience</h3>
                        {resumeData.experience.map((exp, index) => (
                            <div key={index} className="mb-4 p-4 rounded-lg bg-gray-900 border border-gray-700">
                                <div className="flex justify-between items-center">
                                    <h4 className="text-xl font-bold text-white">{exp.role}</h4>
                                    <span className="text-gray-400 text-sm">{exp.duration}</span>
                                </div>
                                <p className="text-lg text-gray-300">{exp.company}</p>
                                <p className="mt-2 text-gray-400">{exp.description}</p>
                            </div>
                        ))}
                    </div>
                    <div className="mb-8">
                        <h3 className="text-2xl font-semibold text-teal-400 mb-4">Education</h3>
                        {resumeData.education.map((edu, index) => (
                            <div key={index} className="mb-4 p-4 rounded-lg bg-gray-900 border border-gray-700">
                                <h4 className="text-xl font-bold text-white">{edu.degree}</h4>
                                <p className="text-lg text-gray-300">{edu.school}</p>
                                <p className="mt-2 text-gray-400">{edu.duration}</p>
                            </div>
                        ))}
                    </div>
                    <div>
                        <h3 className="text-2xl font-semibold text-teal-400 mb-4">Skills</h3>
                        <div className="flex flex-wrap gap-2">
                            {resumeData.skills.map((skill, index) => (
                                <span key={index} className="bg-teal-500 text-white px-4 py-2 rounded-full font-medium">
                                    {skill.label}
                                </span>
                            ))}
                        </div>
                    </div>
                </div>
                {/* Just for testing */}
                <div>
                    Test getting data from server here.
                    <br />
                    <button onClick={async () => {
                        await fetchResumeDataFromServer();
                    }}
                    >
                        test
                    </button>
                </div>
            </div>
        )
    } else return (<div>Undefined behavior</div>);
}