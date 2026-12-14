import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import GlobalData from '../../globalData/GlobalData';
import { makeAuthPost } from '../../callApi/Fetch';
import { LoadingMask } from '../../components/LoadingMask';

export const AuthPage = () => {
    const [password, setPassword] = useState('');
    const [isLoading, setIsLoading] = useState(false);
    const navigate = useNavigate();
    // Pages that send you here on a 401 pass where to come back to.
    const returnTo = (useLocation().state as { from?: string } | null)?.from ?? '/';

    const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        setIsLoading(true);

        try {
            const response = await makeAuthPost(password);
            if (response) {
                GlobalData.setBearerToken(response);
                navigate(returnTo);
            } else {
                alert('Incorrect password');
            }
        } catch (error) {
            alert('Incorrect password');
        } finally {
            setIsLoading(false);
        }
    };

    if (isLoading) return <LoadingMask />;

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
};
