// The ui (and the starter code) was was designed by Gemini canvas using the following prompt:

/*
Make me a beautiful, simple personal website. I want four page designs. 
A home page, a resume page where I can put my full resume, a projects 
page where people can explore my different projects and sort by categories,
and then an individual project page containing more details about each project.
*/


import React, { useState, useEffect } from 'react';
import { Home as HomeIcon, FileText, Briefcase, ChevronLeft } from 'lucide-react';
import { BrowserRouter, Routes, Route, Link, useParams } from 'react-router-dom';
import {ResumePage} from './pages/resume/ResumePage';
import {ProjectsPage} from './pages/projects/ProjectsPage';
import {ProjectDetailPage} from './pages/projects/ProjectDetailPage';
import GlobalData from './globalData/GlobalData';


// Component for the navigation header. Uses Link components.
const NavHeader = () => {
  return (
    <nav className="fixed top-0 left-0 right-0 z-50 bg-gray-900 border-b border-gray-700 shadow-lg">
      <div className="container mx-auto px-4 py-4 flex justify-between items-center">
        <h1 className="text-xl font-bold text-white tracking-widest uppercase">Jane Doe</h1>
        <ul className="flex space-x-6">
          <li>
            <Link to="/" className="text-gray-300 hover:text-white transition-colors duration-200 flex items-center gap-1">
              <HomeIcon size={18} /> Home
            </Link>
          </li>
          <li>
            <Link to="/resume" className="text-gray-300 hover:text-white transition-colors duration-200 flex items-center gap-1">
              <FileText size={18} /> Resume
            </Link>
          </li>
          <li>
            <Link to="/projects" className="text-gray-300 hover:text-white transition-colors duration-200 flex items-center gap-1">
              <Briefcase size={18} /> Projects
            </Link>
          </li>
        </ul>
      </div>
    </nav>
  );
};

// Component for the Home page.
const HomePage = () => (
  <div className="flex flex-col items-center justify-center min-h-screen text-center p-4">
    <div className="w-48 h-48 md:w-64 md:h-64 bg-gray-700 rounded-full mb-6 overflow-hidden border-4 border-teal-500 shadow-xl">
      <img src={require('./headshot.jpeg')} alt="Profile" className="w-full h-full object-cover" />
    </div>
    <h2 className="text-4xl md:text-5xl font-extrabold text-white mb-2">Hello, I'm Phillip Vanderlaat.</h2>
    <p className="text-2xl text-teal-400 font-semibold mb-4">SWE</p>
    <p className="max-w-xl text-lg text-gray-300 leading-relaxed">Summary about me</p>
    <div className="mt-8">
      <Link
        to="/projects"
        className="bg-teal-500 text-white font-bold py-3 px-8 rounded-full shadow-lg hover:bg-teal-600 transition-colors duration-200 transform hover:scale-105"
      >
        View My Work
      </Link>
    </div>
  </div>
);

// The main App component uses Routes and Route components to define the application's paths.
const App = () => {
  GlobalData.initializeGlobalData()
  return (
    <BrowserRouter>
      <div className="bg-gray-900 text-gray-200 min-h-screen font-sans">
        <NavHeader />
        <main className="pt-20">
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/home" element={<HomePage />} />
            <Route path="/resume" element={<ResumePage />} />
            <Route path="/projects" element={<ProjectsPage />} />
            <Route path="/projects/:projectId" element={<ProjectDetailPage />} />

            {/* Leaving this here as an example of how to pass data into the component. */}
            {/* <Route path="/resume" element={<ResumePage initialData={GlobalData.getGlobalData()} />} /> */}
          </Routes>
        </main>
        <footer className="w-full text-center py-4 bg-gray-900 border-t border-gray-700 text-gray-400 text-sm mt-8">
          © {new Date().getFullYear()} Jane Doe. All Rights Reserved. Test ci cd for a 4th and final time.
        </footer>
      </div>
    </BrowserRouter>
  );
};

export default App;
