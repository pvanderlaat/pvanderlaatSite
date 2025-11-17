import React, { useState, useEffect } from 'react';
import { Home as HomeIcon, FileText, Briefcase, ChevronLeft } from 'lucide-react';
import { BrowserRouter, Routes, Route, Link, useParams } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest } from '../../callApi/Fetch';
import { LoadingMask } from '../../components/LoadingMask';
import { EditFieldWrapper } from '../../components/EditFieldWrapper';

// Component for the Home page.
export const HomePage = () => {
    const resumeKey = "resume";
    const [resumeData, setResumeData] = useState(GlobalData.getFromGlobalData(resumeKey));
    const [isLoading, setIsLoading] = useState(!resumeData);

    async function fetchResumeDataFromServer() {
        setIsLoading(true);
        const newResumeData = await makeGetRequest(resumeKey);
        setResumeData(newResumeData);
        setIsLoading(false);
        return newResumeData;
    }
    useEffect(() => { if (!resumeData) fetchResumeDataFromServer() }, []);

    const BaseFieldWrapper = ({ html, tableKey, id, field, fieldText }) => (
            <EditFieldWrapper
                startCallback={() => {
                    setIsLoading(true);
                }}
                endpoint={resumeKey}
                html={html}
                table={tableKey}
                id={id}
                field={field}
                fieldText={fieldText}
                endCallback={(newResumeData) => {
                    setResumeData(newResumeData);
                    setIsLoading(false);
                }}
            />
        );

    if (isLoading) {
        return <LoadingMask />;
    } else if (resumeData) {
        return (
          <div className="flex flex-col items-center justify-center min-h-screen text-center p-4">
            <div className="w-48 h-48 md:w-64 md:h-64 bg-gray-700 rounded-full mb-6 overflow-hidden border-4 border-teal-500 shadow-xl">
              <img src={require('../../headshot.jpeg')} alt="Profile" className="w-full h-full object-cover" />
            </div>
            <h2 className="text-4xl md:text-5xl font-extrabold text-white mb-2">Hello, I'm {resumeData.name}.</h2>
            <BaseFieldWrapper
                html={<p className="text-2xl text-teal-400 font-semibold mb-4">{resumeData.title}</p>}
                tableKey={resumeKey}
                id="resume_id = 1"
                field="title"
                fieldText={resumeData.title}
            />
            <BaseFieldWrapper
                html={<p className="max-w-xl text-lg text-gray-300 leading-relaxed">{resumeData.shortSummary}</p>}
                tableKey={resumeKey}
                id="resume_id = 1"
                field="shortSummary"
                fieldText={resumeData.shortSummary}
            />
            <div className="mt-8 flex items-center justify-center gap-4">
              <Link
                to="/resume"
                className="bg-teal-500 text-white font-bold py-3 px-8 rounded-full shadow-lg hover:bg-teal-600 transition-colors duration-200 transform hover:scale-105"
              >
                Resume
              </Link>
              <Link
                to="/projects"
                className="bg-teal-500 text-white font-bold py-3 px-8 rounded-full shadow-lg hover:bg-teal-600 transition-colors duration-200 transform hover:scale-105"
              >
                My Work
              </Link>
            </div>
          </div>
        )
    } else return (<div>Undefined behavior</div>);
}