import React, { useState, useEffect } from 'react';
import { Home as HomeIcon, FileText, Briefcase, ChevronLeft } from 'lucide-react';
import { DeleteButton } from '../../components/DeleteButton';
import { AddButton } from '../../components/AddButton';
import { BrowserRouter, Routes, Route, Link, useParams } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest } from '../../callApi/Fetch';
import { LoadingMask } from '../../components/LoadingMask';
import { EditFieldWrapper } from '../../components/EditFieldWrapper';


export const ProjectDetailPage = () => {
  const projectsKey = "projects";
  const projectTechKey = "projectTechnologies";
  const [projectsData, setProjectsData] = useState(GlobalData.getFromGlobalData(projectsKey));
  const { projectId } = useParams();
  console.log("ProjectDetailPage projectId:", projectId);
  const [project, setProject] = useState(projectsData ? projectsData.find(p => p.project_id == projectId) : null);
  console.log("ProjectDetailPage project:", project);
  const [isLoading, setIsLoading] = useState(!project);

  function updateProjectFromData(data) {
    setProjectsData(data);
    const updatedProject = data.find(p => p.project_id == projectId);
    setProject(updatedProject);
  }

  async function fetchProjectsDataFromServer() {
    setIsLoading(true);
    const newProjectsData = await makeGetRequest(projectsKey);
    updateProjectFromData(newProjectsData);
    setIsLoading(false);
    return newProjectsData;
  }
  useEffect(() => { if (!projectsData) fetchProjectsDataFromServer() }, []);

  const BaseFieldWrapper = ({ html, tableKey, idField, idValue, idField2, idValue2, field, fieldText, adminOnly }) => (
    <EditFieldWrapper
      startCallback={() => {
        setIsLoading(true);
      }}
      endpoint={"projects"}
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
    />
  );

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
      <BaseFieldWrapper
        html={<p className="mt-6 text-gray-300 leading-relaxed">{project.long_description}</p>}
        tableKey={projectsKey}
        idField="project_id"
        idValue={project.project_id}
        field="long_description"
        fieldText={project.long_description}
      />
      <div className="mt-8">
        <div className="flex flex-row space-x-4">
          <h3 className="text-2xl font-semibold text-teal-400 mb-4">Technologies Used</h3>
          <AddButton
              onStart={() => {
                  setIsLoading(true);
              }}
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
              <div>
                <DeleteButton
                  onStart={() => {
                    setIsLoading(true);
                  }}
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
                    <span key={index} className="bg-teal-500 text-white px-4 py-2 rounded-full font-medium">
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
            )
          })}
        </div>
      </div>
    </div>
  );
};
