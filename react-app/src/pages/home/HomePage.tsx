import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest } from '../../callApi/Fetch';
import { LoadingMask } from '../../components/LoadingMask';
import { EditFieldWrapper } from '../../components/EditFieldWrapper';
import { CachedImage } from '../../components/CachedImage';
import { ResumeData } from '../../types';
import headshotImage from '../../headshot.jpeg';

interface BaseFieldWrapperProps {
    html: React.ReactElement;
    tableKey: string;
    idField: string;
    idValue: string | number;
    field: string;
    fieldText: string;
    richText?: boolean;
}

export const HomePage = () => {
    const resumeKey = "resume";
    const [resumeData, setResumeData] = useState<ResumeData | null>(GlobalData.getFromGlobalData(resumeKey) as ResumeData | null);
    const [isLoading, setIsLoading] = useState(!resumeData);

    async function fetchResumeDataFromServer() {
        setIsLoading(true);
        const newResumeData = await makeGetRequest(resumeKey);
        setResumeData(newResumeData);
        setIsLoading(false);
        return newResumeData;
    }

    // eslint-disable-next-line react-hooks/exhaustive-deps
    useEffect(() => { if (!resumeData) fetchResumeDataFromServer(); }, []);

    const BaseFieldWrapper = ({ html, tableKey, idField, idValue, field, fieldText, richText = false }: BaseFieldWrapperProps) => (
        <EditFieldWrapper
            startCallback={() => setIsLoading(true)}
            endpoint={resumeKey}
            html={html}
            table={tableKey}
            idField={idField}
            idValue={idValue}
            field={field}
            fieldText={fieldText}
            endCallback={(newResumeData) => {
                setResumeData(newResumeData);
                setIsLoading(false);
            }}
            richText={richText}
        />
    );

    if (isLoading) return <LoadingMask />;

    if (resumeData) {
        return (
            <div data-log="home-hero" className="flex flex-col items-center justify-center min-h-screen text-center p-4">
                <div className="w-48 h-48 md:w-64 md:h-64 bg-gray-700 rounded-full mb-6 overflow-hidden border-4 border-teal-500 shadow-xl">
                    <CachedImage src={headshotImage} alt="Profile" className="w-full h-full object-cover" />
                </div>
                <h2 className="text-4xl md:text-5xl font-extrabold text-white mb-2">Hello, I'm {resumeData.name}.</h2>
                <BaseFieldWrapper
                    html={<p className="text-2xl text-teal-400 font-semibold mb-4">{resumeData.title}</p>}
                    tableKey={resumeKey}
                    idField="resume_id"
                    idValue={1}
                    field="title"
                    fieldText={resumeData.title}
                />
                <BaseFieldWrapper
                    html={<p className="max-w-xl text-lg text-gray-300 leading-relaxed text-center">{resumeData.shortSummary}</p>}
                    tableKey={resumeKey}
                    idField="resume_id"
                    idValue={1}
                    field="shortSummary"
                    fieldText={resumeData.shortSummary}
                    richText={true}
                />
                <div className="mt-8 flex items-center justify-center gap-4">
                    <Link to="/resume" data-log="home-resume-button" className="bg-teal-500 text-white font-bold py-3 px-8 rounded-full shadow-lg hover:bg-teal-600 transition-colors duration-200 transform hover:scale-105">
                        Resume
                    </Link>
                    <Link to="/projects" data-log="home-projects-button" className="bg-teal-500 text-white font-bold py-3 px-8 rounded-full shadow-lg hover:bg-teal-600 transition-colors duration-200 transform hover:scale-105">
                        My Work
                    </Link>
                </div>
            </div>
        );
    }

    return <div>Undefined behavior</div>;
};
