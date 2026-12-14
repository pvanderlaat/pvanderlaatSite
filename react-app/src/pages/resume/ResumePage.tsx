import React, { useState, useEffect } from 'react';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest } from '../../callApi/Fetch';
import { LoadingMask } from '../../components/LoadingMask';
import { EditFieldWrapper } from '../../components/EditFieldWrapper';
import { DeleteButton } from '../../components/DeleteButton';
import { AddButton } from '../../components/AddButton';
import ResumeFileComponent from '../../components/ResumeFileComponent';
import { ResumeData, Experience } from '../../types';

interface BaseFieldWrapperProps {
    html: React.ReactElement;
    tableKey: string;
    idField: string;
    idValue: string | number;
    field: string;
    fieldText: string;
    adminOnly?: boolean;
    richText?: boolean;
}

type ExperienceWithOrder = Experience & { __order: number };

export const ResumePage = () => {
    const resumeKey = "resume";
    const experienceKey = "experience";
    const educationKey = "education";

    const sortResumeExperience = (resume: ResumeData | null | undefined): ResumeData | null | undefined => {
        if (!resume) return resume;
        const experiences = Array.isArray(resume.experience) ? [...resume.experience] : [];

        const isIntegerString = (val: unknown): boolean => {
            if (val === null || val === undefined) return false;
            if (typeof val === 'number') return Number.isInteger(val);
            const s = String(val).trim();
            return /^-?\d+$/.test(s);
        };

        const valid: ExperienceWithOrder[] = [];
        const invalid: Experience[] = [];
        experiences.forEach((exp) => {
            if (isIntegerString(exp?.order_text)) {
                const parsed = parseInt(String(exp.order_text).trim(), 10);
                valid.push({ ...exp, __order: parsed });
            } else {
                invalid.push(exp);
            }
        });

        valid.sort((a, b) => a.__order - b.__order);
        const sorted = valid.map(({ __order, ...copy }): Experience => copy).concat(invalid);
        return { ...resume, experience: sorted };
    };

    const initialResume = GlobalData.getFromGlobalData(resumeKey) as ResumeData | null;
    const [resumeData, setResumeData] = useState<ResumeData | null | undefined>(() => sortResumeExperience(initialResume));
    const applySortedResume = (newData: ResumeData) => setResumeData(sortResumeExperience(newData));
    const [isLoading, setIsLoading] = useState(!resumeData);

    async function makeCallToServer(callback: () => Promise<ResumeData>): Promise<ResumeData> {
        setIsLoading(true);
        const newResumeData = await callback();
        applySortedResume(newResumeData);
        setIsLoading(false);
        return newResumeData;
    }

    async function fetchResumeDataFromServer() {
        return makeCallToServer(() => makeGetRequest(resumeKey));
    }

    // eslint-disable-next-line react-hooks/exhaustive-deps
    useEffect(() => { if (!resumeData) fetchResumeDataFromServer(); }, []);

    const BaseFieldWrapper = ({ html, tableKey, idField, idValue, field, fieldText, adminOnly, richText = false }: BaseFieldWrapperProps) => (
        <EditFieldWrapper
            startCallback={() => setIsLoading(true)}
            endpoint="resume"
            html={html}
            table={tableKey}
            idField={idField}
            idValue={idValue}
            field={field}
            fieldText={fieldText}
            endCallback={(newResumeData) => {
                applySortedResume(newResumeData);
                setIsLoading(false);
            }}
            adminOnly={adminOnly}
            richText={richText}
        />
    );

    if (isLoading) return <LoadingMask />;

    if (resumeData) {
        return (
            <div>
                <div className="max-w-7xl mx-auto p-6 md:p-8 lg:p-10 bg-gray-800 rounded-xl shadow-2xl mt-24 mb-10">
                    <div data-log="resume-header" className="flex justify-between w-full border-b-2 border-teal-500">
                        <h2 className="text-4xl font-bold text-white mb-6 pb-2">Resume</h2>
                        <ResumeFileComponent />
                    </div>
                    <div className="mb-8" data-log="resume-summary">
                        <h3 className="text-2xl font-semibold text-teal-400 mb-2">Summary</h3>
                        <BaseFieldWrapper
                            html={<p className="text-gray-300 leading-relaxed">{resumeData.summary}</p>}
                            tableKey={resumeKey}
                            idField="resume_id"
                            idValue={1}
                            field="summary"
                            fieldText={resumeData.summary}
                            richText={true}
                        />
                    </div>
                    <div className="mb-8" data-log="resume-experience">
                        <div className="flex flex-row">
                            <h3 className="text-2xl font-semibold text-teal-400 mb-4">Experience</h3>
                            <AddButton
                                onStart={() => setIsLoading(true)}
                                endpoint="resume"
                                table="experience"
                                idField="experience_id"
                                idValue={null}
                                onSuccess={(newData) => {
                                    applySortedResume(newData);
                                    setIsLoading(false);
                                }}
                            />
                        </div>
                        {resumeData.experience.map((exp, index) => (
                            <div key={index} className="mb-4 p-4 rounded-lg bg-gray-900 border border-gray-700 flex flex-col relative" data-log="resume-experience-item" data-log-id={String(exp.experience_id)}>
                                <DeleteButton
                                    onStart={() => setIsLoading(true)}
                                    endpoint="resume"
                                    table="experience"
                                    idField="experience_id"
                                    idValue={exp.experience_id}
                                    onSuccess={(newData) => {
                                        applySortedResume(newData);
                                        setIsLoading(false);
                                    }}
                                />
                                <div className="flex justify-between items-center">
                                    <BaseFieldWrapper
                                        html={<h4 className="text-xl font-bold text-white">{exp.role}</h4>}
                                        tableKey={experienceKey}
                                        idField="experience_id"
                                        idValue={exp.experience_id}
                                        field="role"
                                        fieldText={exp.role}
                                    />
                                    <BaseFieldWrapper
                                        html={<span className="text-gray-400 text-sm">{exp.duration}</span>}
                                        tableKey={experienceKey}
                                        idField="experience_id"
                                        idValue={exp.experience_id}
                                        field="duration"
                                        fieldText={exp.duration}
                                    />
                                </div>
                                <BaseFieldWrapper
                                    html={<p className="text-lg text-gray-300">{exp.company}</p>}
                                    tableKey={experienceKey}
                                    idField="experience_id"
                                    idValue={exp.experience_id}
                                    field="company"
                                    fieldText={exp.company}
                                />
                                <BaseFieldWrapper
                                    html={<p className="mt-2 text-gray-400">{exp.description}</p>}
                                    tableKey={experienceKey}
                                    idField="experience_id"
                                    idValue={exp.experience_id}
                                    field="description"
                                    fieldText={exp.description}
                                    richText={true}
                                />
                                <BaseFieldWrapper
                                    html={<p className="mt-2 text-gray-400">{String(exp.order_text ?? '')}</p>}
                                    tableKey={experienceKey}
                                    idField="experience_id"
                                    idValue={exp.experience_id}
                                    field="order_text"
                                    fieldText={String(exp.order_text ?? '')}
                                    adminOnly={true}
                                />
                            </div>
                        ))}
                    </div>
                    <div className="mb-8" data-log="resume-education">
                        <h3 className="text-2xl font-semibold text-teal-400 mb-4">Education</h3>
                        {resumeData.education.map((edu, index) => (
                            <div key={index} className="mb-4 p-4 rounded-lg bg-gray-900 border border-gray-700 flex flex-col">
                                <BaseFieldWrapper
                                    html={<h4 className="text-xl font-bold text-white">{edu.degree}</h4>}
                                    tableKey={educationKey}
                                    idField="education_id"
                                    idValue={edu.education_id}
                                    field="degree"
                                    fieldText={edu.degree}
                                />
                                <BaseFieldWrapper
                                    html={<p className="text-lg text-gray-300">{edu.school}</p>}
                                    tableKey={educationKey}
                                    idField="education_id"
                                    idValue={edu.education_id}
                                    field="school"
                                    fieldText={edu.school}
                                />
                                <BaseFieldWrapper
                                    html={<p className="mt-2 text-gray-400">{edu.duration}</p>}
                                    tableKey={educationKey}
                                    idField="education_id"
                                    idValue={edu.education_id}
                                    field="duration"
                                    fieldText={edu.duration}
                                />
                            </div>
                        ))}
                    </div>
                    <div data-log="resume-skills">
                        <div className="flex flex-row">
                            <h3 className="text-2xl font-semibold text-teal-400 mb-4">Skills</h3>
                            <AddButton
                                onStart={() => setIsLoading(true)}
                                endpoint="resume"
                                table="skills"
                                onSuccess={async () => {
                                    await fetchResumeDataFromServer();
                                    setIsLoading(false);
                                }}
                            />
                        </div>
                        <div className="flex flex-wrap gap-4">
                            {resumeData.skills.map((skill, index) => (
                                <div key={index}>
                                    <DeleteButton
                                        onStart={() => setIsLoading(true)}
                                        endpoint="resume"
                                        table="skills"
                                        idField="skill_id"
                                        idValue={skill.skill_id}
                                        onSuccess={async () => {
                                            await fetchResumeDataFromServer();
                                            setIsLoading(false);
                                        }}
                                    />
                                    <BaseFieldWrapper
                                        html={
                                            <span className="bg-teal-500 text-white px-4 py-2 rounded-full font-medium">
                                                {skill.label}
                                            </span>
                                        }
                                        tableKey="skills"
                                        idField="skill_id"
                                        idValue={skill.skill_id}
                                        field="label"
                                        fieldText={skill.label}
                                    />
                                </div>
                            ))}
                        </div>
                    </div>
                </div>
            </div>
        );
    }

    return <div>Undefined behavior</div>;
};
