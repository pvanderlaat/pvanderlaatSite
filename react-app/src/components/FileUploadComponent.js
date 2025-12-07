import React, { useState } from 'react';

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

  const handleUpload = () => {
    if (selectedFile) {
      // Here you would typically send the file to a server
      // using FormData and an API call (e.g., fetch or Axios).
      console.log('Uploading file:', selectedFile.name);
      const formData = new FormData();
      formData.append('file', selectedFile);
      fetch('http://localhost:8080/api/resumepdf', {
        method: 'POST',
        body: formData,
      })
      .then(response => response.json())
      .then(data => console.log('Upload success:', data))
      .catch(error => console.error('Upload error:', error));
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