import React, { useState, useEffect } from 'react';
import { Home as HomeIcon, FileText, Briefcase, ChevronLeft } from 'lucide-react';
import { BrowserRouter, Routes, Route, Link, useParams } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest } from '../../callApi/Fetch';
import { LoadingMask } from '../../components/LoadingMask';
import { DeleteButton } from '../../components/DeleteButton';
import { AddButton } from '../../components/AddButton';

// Component for the Projects page. Uses Link components.
export const ProjectsPage = () => {
  const projectsKey = "projects";
  const [projectsData, setProjectsData] = useState(GlobalData.getFromGlobalData(projectsKey));
  const [isLoading, setIsLoading] = useState(!projectsData);

      // State is needed here for filtering projects.
    const [filter, setFilter] = React.useState('All');

  async function fetchProjectsDataFromServer() {
    setIsLoading(true);
    const newProjectsData = await makeGetRequest(projectsKey);
    setProjectsData(newProjectsData);
    setIsLoading(false);
    return newProjectsData;
  }
  useEffect(() => { if (!projectsData) fetchProjectsDataFromServer() }, []);

    if (isLoading) {
    return <LoadingMask />;
  } else if (projectsData) {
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
                // fetch fresh data from server in case backend didn't return all data
                await fetchProjectsDataFromServer();
                setIsLoading(false);
              }}
            />
          </div>
        </div>
        {/* TODO: Handle case where projects are empty and/or categories are empty. */}
        <div className="flex flex-wrap justify-center gap-2 mb-8">
          {categories.map(cat => (
            <button
              key={cat}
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
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-8">
          {filteredProjects.map(project => (
            <div key={project.project_id} className="relative">
              <Link
                to={`/projects/${project.project_id}`}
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
                  idField={"project_id"}
                  idValue={project.project_id}
                  onSuccess={async () => {
                    // Refresh projects list from server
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
};
