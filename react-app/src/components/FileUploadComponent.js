import { useState } from 'react';
import { makePostRequestForResumePdf } from '../callApi/Fetch.js';

function FileUploadComponent() {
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

  return (
    <div>
      <input type="file" onChange={handleFileChange} />
      {selectedFile && (
        <p>Selected file: {selectedFile.name}</p>
      )}
      <button onClick={handleUpload} disabled={!selectedFile}>
        Upload
      </button>
    </div>
  );
}

export default FileUploadComponent;