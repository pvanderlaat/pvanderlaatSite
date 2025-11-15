import React, { useState, useEffect } from 'react';
import { Home as HomeIcon, FileText, Briefcase, ChevronLeft } from 'lucide-react';
import { BrowserRouter, Routes, Route, Link, useParams } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest } from '../../callApi/Fetch';

// TODO: Put into shared file.
const LoadingMask = () => (
  <div className="flex justify-center items-center h-screen bg-gray-900 transition-opacity duration-5000 ease-in-out">
    <div className="animate-spin rounded-full h-32 w-32 border-t-4 border-b-4 border-teal-500"></div>
  </div>
);

export const ProjectDetailPage = () => {
  const [projectsData, setProjectsData] = useState(GlobalData.getFromGlobalData("projects"));
  const { projectId } = useParams();
  const [project, setProject] = useState(projectsData ? projectsData.find(p => p.project_id == projectId) : null);
  const [isLoading, setIsLoading] = useState(!project);

  async function fetchProjectsDataFromServer() {
    setIsLoading(true);
    const newProjectsData = await makeGetRequest("projects");
    setProjectsData(newProjectsData);
    setProject(projectsData.find(p => p.project_id === projectId));
    setIsLoading(false);
    return newProjectsData;
  }
  useEffect(() => { if (!projectsData) fetchProjectsDataFromServer() }, []);

  if (isLoading) {
    return <LoadingMask />;
  }

  if (!project) {
    return (
      <div className="max-w-[90vw] mx-auto mt-24 p-6 text-center">
        <p className="text-gray-300">Project not found.</p>
        <Link
          to="/projects"
          className="mt-4 bg-teal-500 text-white font-bold py-2 px-6  w-fit rounded-full hover:bg-teal-600 transition-colors duration-200 flex items-center mx-auto"
        >
          <ChevronLeft size={18} className="mr-2" /> Back to Projects
        </Link>
      </div>
    );
  }

  return (
    <div className="max-w-[90vw] mx-auto p-6 md:p-8 lg:p-10 bg-gray-800 rounded-xl shadow-2xl mt-24 mb-10">
      <Link
        to="/projects"
        className="bg-gray-700 text-white font-bold py-2 w-fit px-6 rounded-full hover:bg-gray-600 transition-colors duration-200 flex items-center mb-6"
      >
        <ChevronLeft size={18} className="mr-2" /> Back to Projects
      </Link>
      <h2 className="text-4xl font-bold text-white mb-2">{project.title}</h2>
      <span className="bg-gray-900 text-teal-400 text-lg font-semibold px-4 py-1 rounded-full">{project.category}</span>
      {/* TODO: BRING BACK THE LONG DESCRIPTION */}
      {/* <p className="mt-6 text-gray-300 leading-relaxed">{project.longDescription}</p> */}
      <div className="mt-8">
        <h3 className="text-2xl font-semibold text-teal-400 mb-4">Technologies Used</h3>
        <div className="flex flex-wrap gap-2">
          {project.technologies.split(',').map((tech, index) => (
            <span key={index} className="bg-teal-500 text-white px-4 py-2 rounded-full font-medium">
              {tech.trim()}
            </span>
          ))}
        </div>
      </div>
    </div>
  );
};
