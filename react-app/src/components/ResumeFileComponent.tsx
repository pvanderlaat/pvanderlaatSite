import { useState } from 'react';
import { makePostRequestForResumePdf, getApiPath } from '../callApi/Fetch';
import GlobalData from '../globalData/GlobalData';

function ResumeFileComponent() {
    const [selectedFile, setSelectedFile] = useState<File | null>(null);

    const handleFileChange = (event: React.ChangeEvent<HTMLInputElement>) => {
        if (event.target.files && event.target.files.length > 0) {
            setSelectedFile(event.target.files[0]);
        } else {
            setSelectedFile(null);
        }
    };

    const handleUpload = async () => {
        if (selectedFile) {
            const formData = new FormData();
            formData.append('file', selectedFile);
            await makePostRequestForResumePdf(formData);
        }
    };

    if (!GlobalData.hasBearerToken()) {
        return (
            <div>
                <a href={getApiPath("resumepdf")} download target="_blank" rel="noreferrer" data-log="resume-download-button">
                    <div className="bg-teal-500 text-white font-bold py-2 px-2 rounded-full shadow-lg hover:bg-teal-600 transition-colors duration-200 transform hover:scale-105 text-xs sm:text-base">
                        Download 1-Page PDF
                    </div>
                </a>
            </div>
        );
    }

    return (
        <div>
            <input type="file" onChange={handleFileChange} />
            {selectedFile && (
                <p>Selected file: {selectedFile.name}</p>
            )}
            <button onClick={handleUpload} disabled={!selectedFile} className="bg-teal-500 text-white font-bold py-3 px-8 rounded-full shadow-lg hover:bg-teal-600 transition-colors duration-200 transform hover:scale-105">
                Upload
            </button>
        </div>
    );
}

export default ResumeFileComponent;
