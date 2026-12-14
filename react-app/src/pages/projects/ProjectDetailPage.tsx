import React, { useState, useEffect } from 'react';
import { ChevronLeft } from 'lucide-react';
import { DeleteButton } from '../../components/DeleteButton';
import { AddButton } from '../../components/AddButton';
import { Link, useParams, useLocation } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest, makePostRequestForProjectImage } from '../../callApi/Fetch';
import { LoadingMask } from '../../components/LoadingMask';
import { CachedImage } from '../../components/CachedImage';
import { EditFieldWrapper } from '../../components/EditFieldWrapper';
import { Project } from '../../types';

interface BaseFieldWrapperProps {
    html: React.ReactElement;
    tableKey: string;
    idField: string;
    idValue: string | number;
    idField2?: string;
    idValue2?: string | number;
    field: string;
    fieldText: string;
    adminOnly?: boolean;
    richText?: boolean;
}

export function buildBackTo(state: unknown): string {
    const category = (state as { category?: string } | null)?.category;
    return category ? `/projects?category=${encodeURIComponent(category)}` : '/projects';
}

export const ProjectDetailPage = () => {
    const projectsKey = "projects";
    const projectTechKey = "projectTechnologies";
    const [projectsData, setProjectsData] = useState<Project[] | null>(GlobalData.getFromGlobalData(projectsKey) as Project[] | null);
    const { projectId } = useParams<{ projectId: string }>();
    const location = useLocation();
    const backTo = buildBackTo(location.state);
    const [project, setProject] = useState<Project | null | undefined>(
        projectsData ? projectsData.find(p => String(p.project_id) === projectId) : null
    );
    const [isLoading, setIsLoading] = useState(!project);
    const [selectedFile, setSelectedFile] = useState<File | null>(null);
    const [imageLoaded, setImageLoaded] = useState(false);

    useEffect(() => {
        setImageLoaded(false);
    }, [project?.image_url]);

    function updateProjectFromData(data: Project[]) {
        setProjectsData(data);
        const updatedProject = data.find(p => String(p.project_id) === projectId);
        setProject(updatedProject);
    }

    async function fetchProjectsDataFromServer() {
        setIsLoading(true);
        const newProjectsData = await makeGetRequest(projectsKey);
        updateProjectFromData(newProjectsData);
        setIsLoading(false);
        return newProjectsData;
    }

    const handleImageFileChange = (event: React.ChangeEvent<HTMLInputElement>) => {
        if (event.target.files && event.target.files.length > 0) {
            setSelectedFile(event.target.files[0]);
        } else {
            setSelectedFile(null);
        }
    };

    const handleImageUpload = async () => {
        if (!selectedFile || !project) return;

        setIsLoading(true);
        try {
            const formData = new FormData();
            formData.append('file', selectedFile);
            const updatedProjects = await makePostRequestForProjectImage(formData, project.project_id);
            updateProjectFromData(updatedProjects);
            setSelectedFile(null);
        } catch (error) {
            alert('Error uploading image: ' + (error instanceof Error ? error.message : String(error)));
        } finally {
            setIsLoading(false);
        }
    };

    // eslint-disable-next-line react-hooks/exhaustive-deps
    useEffect(() => { if (!projectsData) fetchProjectsDataFromServer(); }, []);

    const BaseFieldWrapper = ({ html, tableKey, idField, idValue, idField2, idValue2, field, fieldText, adminOnly, richText = false }: BaseFieldWrapperProps) => (
        <EditFieldWrapper
            startCallback={() => setIsLoading(true)}
            endpoint="projects"
            html={html}
            table={tableKey}
            idField={idField}
            idValue={idValue}
            idField2={idField2}
            idValue2={idValue2}
            field={field}
            fieldText={fieldText}
            endCallback={(newData) => {
                updateProjectFromData(newData);
                setIsLoading(false);
            }}
            adminOnly={adminOnly}
            richText={richText}
        />
    );

    if (isLoading) return <LoadingMask />;

    if (!project) {
        return (
            <div className="max-w-[90vw] mx-auto mt-24 p-6 text-center">
                <p className="text-gray-300">Project not found.</p>
                <Link
                    to={backTo}
                    className="mt-4 bg-teal-500 text-white font-bold py-2 px-6 w-fit rounded-full hover:bg-teal-600 transition-colors duration-200 flex items-center mx-auto"
                >
                    <ChevronLeft size={18} className="mr-2" /> Back to Projects
                </Link>
            </div>
        );
    }

    return (
        <div className="max-w-7xl mx-auto p-6 md:p-8 lg:p-10 bg-gray-800 rounded-xl shadow-2xl mt-24 mb-10">
            <Link
                to={backTo}
                data-log="project-back-button"
                data-log-id={String(project.project_id)}
                className="bg-gray-700 text-white font-bold py-2 w-fit px-6 rounded-full hover:bg-gray-600 transition-colors duration-200 flex items-center mb-6"
            >
                <ChevronLeft size={18} className="mr-2" /> Back to Projects
            </Link>
            {project.image_url && (
                <div className="mt-5 mb-5 flex justify-center">
                    <div className="relative w-full max-w-lg h-64 rounded-lg overflow-hidden bg-gray-700">
                        {!imageLoaded && (
                            <div className="absolute inset-0 bg-gray-700 animate-pulse rounded-lg" />
                        )}
                        <CachedImage
                            src={project.image_url}
                            alt={project.title}
                            className={`absolute inset-0 h-full w-full object-contain rounded-lg transition-opacity duration-500 ${imageLoaded ? 'opacity-100' : 'opacity-0'}`}
                            onLoad={() => setImageLoaded(true)}
                            onError={() => setImageLoaded(true)}
                        />
                    </div>
                </div>
            )}
            {GlobalData.hasBearerToken() && (
                <div className="mt-8 p-6 bg-gray-700 rounded-lg">
                    <h4 className="text-xl font-semibold text-white mb-4">Upload Project Image</h4>
                    <div className="flex flex-col gap-4">
                        <input type="file" onChange={handleImageFileChange} accept="image/*" className="text-gray-300" />
                        {selectedFile && <p className="text-gray-300">Selected file: {selectedFile.name}</p>}
                        <button
                            onClick={handleImageUpload}
                            disabled={!selectedFile}
                            className="bg-teal-500 text-white font-bold py-2 px-4 rounded-lg hover:bg-teal-600 transition-colors duration-200 disabled:opacity-50 disabled:cursor-not-allowed w-fit"
                        >
                            Upload Image
                        </button>
                    </div>
                </div>
            )}
            <div data-log="project-description" data-log-id={String(project.project_id)}>
            <BaseFieldWrapper
                html={<h2 className="text-4xl font-bold text-white mb-2">{project.title}</h2>}
                tableKey={projectsKey}
                idField="project_id"
                idValue={project.project_id}
                field="title"
                fieldText={project.title}
            />
            <BaseFieldWrapper
                html={<span className="bg-gray-900 text-teal-400 text-lg font-semibold px-4 py-1 rounded-full">{project.category}</span>}
                tableKey={projectsKey}
                idField="project_id"
                idValue={project.project_id}
                field="category"
                fieldText={project.category}
            />
            <BaseFieldWrapper
                html={<p className="mt-6 text-gray-300 leading-relaxed">{project.short_description}</p>}
                tableKey={projectsKey}
                idField="project_id"
                idValue={project.project_id}
                field="short_description"
                fieldText={project.short_description}
                adminOnly={true}
            />
            <div className="mt-1" />
            <BaseFieldWrapper
                html={<p className="mt-6 text-gray-300 leading-relaxed">{project.long_description}</p>}
                tableKey={projectsKey}
                idField="project_id"
                idValue={project.project_id}
                field="long_description"
                fieldText={project.long_description}
                richText={true}
            />
            </div>
            <div className="mt-8" data-log="project-technologies" data-log-id={String(project.project_id)}>
                <div className="flex flex-row space-x-4">
                    <h3 className="text-2xl font-semibold text-teal-400 mb-4">Technologies Used</h3>
                    <AddButton
                        onStart={() => setIsLoading(true)}
                        endpoint={projectTechKey}
                        table={projectTechKey}
                        idField="project_id"
                        idValue={project.project_id}
                        onSuccess={async () => {
                            await fetchProjectsDataFromServer();
                        }}
                    />
                </div>
                <div className="flex flex-wrap gap-4">
                    {project.technologies.split(',').map((tech, index) => {
                        if (tech === null || tech.trim() === '') return null;
                        return (
                            <div key={index}>
                                <DeleteButton
                                    onStart={() => setIsLoading(true)}
                                    endpoint={projectTechKey}
                                    table={projectTechKey}
                                    idField="project_id"
                                    idValue={project.project_id}
                                    idField2="technology_name"
                                    idValue2={tech.trim()}
                                    onSuccess={async () => {
                                        await fetchProjectsDataFromServer();
                                    }}
                                />
                                <BaseFieldWrapper
                                    html={
                                        <span className="bg-teal-500 text-white px-4 py-2 rounded-full font-medium">
                                            {tech.trim()}
                                        </span>
                                    }
                                    tableKey={projectTechKey}
                                    idField="project_id"
                                    idValue={project.project_id}
                                    idField2="technology_name"
                                    idValue2={tech.trim()}
                                    field="technology_name"
                                    fieldText={tech.trim()}
                                />
                            </div>
                        );
                    })}
                </div>
            </div>
        </div>
    );
};
