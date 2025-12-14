import { useState, useEffect } from 'react';
import { BrowserRouter, Link, useNavigate } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeAuthPost } from '../../callApi/Fetch';
import { LoadingMask } from '../../components/LoadingMask';
import { EditFieldWrapper } from '../../components/EditFieldWrapper';

// Component for the Auth page.
export const AuthPage = () => {
    const [password, setPassword] = useState('');
    const [isLoading, setIsLoading] = useState(false);
    const navigate = useNavigate();

    const handleSubmit = async (e) => {
        e.preventDefault();
        setIsLoading(true);

        try {
            const response = await makeAuthPost(password);
            // const response = {ok: 'test', token: 'dummyToken2'}; // Dummy response for testing

            if (response) {
                // Store token in cookie
                GlobalData.setBearerToken(response);
                // Navigation to home page on successful authentication
                navigate('/');
            } else {
                // Show alert on unsuccessful authentication
                alert('Incorrect password');
            }
        } catch (error) {
            alert('Incorrect password');
        } finally {
            setIsLoading(false);
        }
    };

    if (isLoading) {
        return <LoadingMask />;
    }

    return (
        <div className="flex flex-col items-center justify-center min-h-screen text-center p-4">
            <h2 className="text-4xl md:text-5xl font-extrabold text-white mb-8">Authentication</h2>
            <form onSubmit={handleSubmit} className="w-full max-w-sm">
                <div className="mb-6">
                    <input
                        type="password"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        placeholder="Enter password"
                        className="w-full px-4 py-3 rounded-lg bg-gray-800 text-white placeholder-gray-400 border border-gray-700 focus:border-teal-500 focus:outline-none transition-colors duration-200"
                        required
                    />
                </div>
                <button
                    type="submit"
                    className="w-full bg-teal-500 text-white font-bold py-3 px-8 rounded-lg shadow-lg hover:bg-teal-600 transition-colors duration-200"
                >
                    Submit
                </button>
            </form>
        </div>
    );
}
