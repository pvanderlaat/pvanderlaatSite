import React, { useState, useEffect } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest } from '../../callApi/Fetch';
import { LoadingMask } from '../../components/LoadingMask';
import { DeleteButton } from '../../components/DeleteButton';
import { AddButton } from '../../components/AddButton';
import { Project } from '../../types';

export const ProjectsPage = () => {
    const projectsKey = "projects";
    const [projectsData, setProjectsData] = useState<Project[] | null>(GlobalData.getFromGlobalData(projectsKey) as Project[] | null);
    const [isLoading, setIsLoading] = useState(!projectsData);
    const [searchParams, setSearchParams] = useSearchParams();
    const filter = searchParams.get('category') ?? 'All';
    const setFilter = (cat: string) => setSearchParams(cat === 'All' ? {} : { category: cat }, { replace: false });

    async function fetchProjectsDataFromServer() {
        setIsLoading(true);
        const newProjectsData = await makeGetRequest(projectsKey);
        setProjectsData(newProjectsData);
        setIsLoading(false);
        return newProjectsData;
    }

    // eslint-disable-next-line react-hooks/exhaustive-deps
    useEffect(() => { if (!projectsData) fetchProjectsDataFromServer(); }, []);

    if (isLoading) return <LoadingMask />;

    if (projectsData) {
        const categories = ['All', ...new Set(projectsData.map(p => p.category))];
        const filteredProjects = filter === 'All' ? projectsData : projectsData.filter(p => p.category === filter);
        return (
            <div className="max-w-6xl mx-auto p-6 md:p-8 lg:p-10 mt-24 mb-10">
                <div className="flex items-center justify-between mb-6">
                    <h2 className="text-4xl font-bold text-white text-center border-b-2 border-teal-500 pb-2">Projects</h2>
                    <div className="flex items-center gap-3">
                        <AddButton
                            onStart={() => setIsLoading(true)}
                            endpoint={projectsKey}
                            table={projectsKey}
                            onSuccess={async () => {
                                await fetchProjectsDataFromServer();
                                setIsLoading(false);
                            }}
                        />
                    </div>
                </div>
                {/* TODO: Handle case where projects are empty and/or categories are empty. */}
                <div data-log="projects-filters" className="flex flex-wrap justify-center gap-2 mb-8">
                    {categories.map(cat => (
                        <button
                            key={cat}
                            data-log="project-filter-button"
                            data-log-id={cat.slice(0, 32)}
                            onClick={() => setFilter(cat)}
                            className={`py-2 px-6 rounded-full font-medium transition-colors duration-200 ${filter === cat
                                ? 'bg-teal-500 text-white shadow-lg'
                                : 'bg-gray-700 text-gray-300 hover:bg-gray-600'
                                }`}
                        >
                            {cat}
                        </button>
                    ))}
                </div>
                <div data-log="projects-grid" className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-8">
                    {filteredProjects.map(project => (
                        <div key={project.project_id} className="relative" data-log="project-card" data-log-id={String(project.project_id)}>
                            <Link
                                to={`/projects/${project.project_id}`}
                                data-log="project-open-button"
                                data-log-id={String(project.project_id)}
                                state={{ category: filter !== 'All' ? filter : undefined }}
                                className="block bg-gray-800 p-6 rounded-xl shadow-xl hover:shadow-2xl hover:scale-105 transition-all duration-300 cursor-pointer border border-gray-700"
                            >
                                <h3 className="text-2xl font-bold text-white mb-2">{project.title}</h3>
                                <span className="bg-gray-700 text-teal-400 text-sm font-semibold px-3 py-1 rounded-full">{project.category}</span>
                                <p className="mt-4 text-gray-300">{project.short_description}</p>
                            </Link>
                            <div style={{ position: 'absolute', top: '8px', right: '8px' }}>
                                <DeleteButton
                                    onStart={() => setIsLoading(true)}
                                    endpoint={projectsKey}
                                    table={projectsKey}
                                    idField="project_id"
                                    idValue={project.project_id}
                                    onSuccess={async () => {
                                        await fetchProjectsDataFromServer();
                                        setIsLoading(false);
                                    }}
                                />
                            </div>
                        </div>
                    ))}
                </div>
            </div>
        );
    }

    return null;
};
