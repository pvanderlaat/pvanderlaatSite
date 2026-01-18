import GlobalData from "../globalData/GlobalData";

export function getApiPath(key) {
    return (process.env.NODE_ENV == "development" ? "http://localhost:8080" : "") + "/api/" + key;
}

export async function makePostRequest(key, bodyData) {
    return await fetchWithOptions("POST", key, bodyData);
}

export async function makePostRequestForResumePdf(formData) {
    const path = getApiPath('resumepdf');
    const headers = {};
    
    // Attach bearer token
    const bearerToken = GlobalData.getBearerToken();
    if (bearerToken) {
        headers["Authorization"] = `Bearer ${bearerToken}`;
    }
    
    return await fetch(path, {
        method: 'POST',
        headers: headers,
        body: formData,
      })
      .then(response => response.json())
      .then(data => console.log('Upload success:', data))
      .catch(error => console.error('Upload error:', error));
}

export async function makePostRequestForProjectImage(formData, projectId) {
    const path = getApiPath('projectImage');
    const headers = {};
    
    // Attach bearer token
    const bearerToken = GlobalData.getBearerToken();
    if (bearerToken) {
        headers["Authorization"] = `Bearer ${bearerToken}`;
    }
    
    // Add project ID as a parameter
    formData.append('project_id', projectId);
    
    return await fetch(path, {
        method: 'POST',
        headers: headers,
        body: formData,
      })
      .then(response => response.json())
      .then(data => {
          console.log('Upload success:', data);
          GlobalData.storeToGlobalData(data, 'projects');
          return data['projects'];
      })
      .catch(error => {
          console.error('Upload error:', error);
          throw error;
      });
}

export async function makeGetForResumePdf() {
    const path = getApiPath('resumepdf');
    const response = await fetch(path);
    if (!response.ok) {
        throw new Error('Network response was not ok');
    }
    const blob = await response.blob();
    return blob;
}

export async function makeAuthPost(password) {
    return await fetchWithOptions("POST", "auth", { password });
}

async function fetchWithOptions(method, key, bodyData) {
    const path = getApiPath(key);

    // Build form-encoded body from structured params (object expected).
    const bodyParams = new URLSearchParams();
    if (!bodyData || typeof bodyData !== 'object') {
        throw new Error('makePostRequest expects an object of parameters (structured API)');
    }
    Object.keys(bodyData).forEach(k => {
        if (bodyData[k] !== undefined && bodyData[k] !== null) {
            bodyParams.append(k, String(bodyData[k]));
        }
    });

    const headers = {
        "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8"
    };

    // Attach bearer token for POST requests
    if (method === "POST") {
        const bearerToken = GlobalData.getBearerToken();
        if (bearerToken) {
            headers["Authorization"] = `Bearer ${bearerToken}`;
        }
    }

    const apiResponse = await fetch(path, {
        method: method,
        headers: headers,
        body: bodyParams.toString()
    });

    // Attempt to parse JSON response, return it and also store to GlobalData when sensible
    let data = null;
    try {
        data = await apiResponse.json();
        // If controller returned an object keyed by the endpoint, store it to global data
        if (data && typeof data === "object") {
            GlobalData.storeToGlobalData(data, key);
        }
    } catch (e) {
        // non-JSON responses (or empty) will simply return null
        data = null;
    }

    return data[key];
}

export async function makeGetRequest(key) {
    const path = getApiPath(key);
    const dataApiResponse = await fetch(path);
    const data = await dataApiResponse.json();
    GlobalData.storeToGlobalData(data, key);
    return data[key];
}
