// The ui (and the starter code) was was designed by Gemini canvas using the following prompt:

/*
Make me a beautiful, simple personal website. I want four page designs.
A home page, a resume page where I can put my full resume, a projects
page where people can explore my different projects and sort by categories,
and then an individual project page containing more details about each project.
*/

import { lazy, Suspense, useEffect, useSyncExternalStore } from 'react';
import { Home as HomeIcon, FileText, Briefcase } from 'lucide-react';
import { BrowserRouter, Routes, Route, Link } from 'react-router-dom';
import { HomePage } from './pages/home/HomePage';
import { ResumePage } from './pages/resume/ResumePage';
import { ProjectsPage } from './pages/projects/ProjectsPage';
import { AuthPage } from './pages/auth/AuthPage';
import { ProjectDetailPage } from './pages/projects/ProjectDetailPage';
import { SpinPage } from './pages/spin/SpinPage';
import { PageTracker } from './telemetry/PageTracker';
import { ScrollToTop } from './components/ScrollToTop';
import { LoadingMask } from './components/LoadingMask';
import GlobalData from './globalData/GlobalData';
import { getAuthStatus } from './callApi/Fetch';

// The telemetry pages carry the chart library; load them only when visited.
const StatsPage = lazy(() => import('./pages/stats/StatsPage').then(m => ({ default: m.StatsPage })));
const AdminTelemetryPage = lazy(() => import('./pages/admin/AdminTelemetryPage').then(m => ({ default: m.AdminTelemetryPage })));

const NavHeader = () => {
    return (
        <nav className="fixed top-0 left-0 right-0 z-50 bg-gray-900 border-b border-gray-700 shadow-lg">
            <div className="container mx-auto px-4 py-4 flex justify-between items-center">
                <h1 className="text-xl font-bold text-white tracking-widest uppercase">Phillip</h1>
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

const App = () => {
    GlobalData.initializeGlobalData();
    // Re-render everything when the admin session starts or ends, so admin controls show or hide.
    useSyncExternalStore(GlobalData.subscribe, () => GlobalData.isSignedIn());

    useEffect(() => {
        // Pages served by the Spring app already say whether you're signed in; the React dev
        // server's page doesn't, so ask.
        if (GlobalData.hasServerSignedInState()) return;
        getAuthStatus()
            .then(signedIn => { if (signedIn) GlobalData.setSignedIn(true); })
            .catch(() => undefined);
    }, []);

    return (
        <BrowserRouter>
            <ScrollToTop />
            <PageTracker />
            <div className="bg-gray-900 text-gray-200 min-h-screen font-sans">
                <NavHeader />
                <main className="pt-4 px-4">
                    <Routes>
                        <Route path="/" element={<HomePage />} />
                        <Route path="/home" element={<HomePage />} />
                        <Route path="/resume" element={<ResumePage />} />
                        <Route path="/projects" element={<ProjectsPage />} />
                        <Route path="/projects/:projectId" element={<ProjectDetailPage />} />
                        <Route path="/auth" element={<AuthPage />} />
                        <Route path="/spin" element={<SpinPage />} />
                        <Route path="/stats" element={<Suspense fallback={<LoadingMask />}><StatsPage /></Suspense>} />
                        <Route path="/admin/telemetry" element={<Suspense fallback={<LoadingMask />}><AdminTelemetryPage /></Suspense>} />
                    </Routes>
                </main>
                <footer className="w-full text-center py-4 bg-gray-900 border-t border-gray-700 text-gray-400 text-sm mt-8"></footer>
            </div>
        </BrowserRouter>
    );
};

export default App;
