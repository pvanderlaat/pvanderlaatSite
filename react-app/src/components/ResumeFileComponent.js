import { useState } from 'react';
import { makePostRequestForResumePdf, makeGetForResumePdf } from '../callApi/Fetch.js';
import GlobalData from '../globalData/GlobalData.js';

function ResumeFileComponent() {
  const [selectedFile, setSelectedFile] = useState(null);

  const handleFileChange = (event) => {
    // Access the selected file(s) from event.target.files
    // For a single file input, it's usually event.target.files[0]
    if (event.target.files && event.target.files.length > 0) {
      setSelectedFile(event.target.files[0]);
    } else {
      setSelectedFile(null);
    }
  };

  const handleFetch = async () => {
    const blob = await makeGetForResumePdf();
    const url = window.URL.createObjectURL(blob);
    window.open(url, '_blank');
    // Clean up the URL after a short delay
    setTimeout(() => window.URL.revokeObjectURL(url), 100);
  }

  const handleUpload = async () => {
    if (selectedFile) {
      // Here you would typically send the file to a server
      // using FormData and an API call (e.g., fetch or Axios).
      console.log('Uploading file:', selectedFile.name);
      const formData = new FormData();
      formData.append('file', selectedFile);
      await makePostRequestForResumePdf(formData);
      
    } else {
      console.log('No file selected.');
    }
  };

  if (!GlobalData.hasBearerToken()) {
    return (
      <div>
        <button onClick={handleFetch} className="bg-teal-500 text-white font-bold py-3 px-8 rounded-full shadow-lg hover:bg-teal-600 transition-colors duration-200 transform hover:scale-105">
          1 page pdf resume
        </button>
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