import GlobalData from "../globalData/GlobalData";

function getApiPath(key) {
    return (process.env.NODE_ENV == "development" ? "http://localhost:8080" : "") + "/api/" + key;
}

export async function makePostRequest(key, bodyData) {
    return await fetchWithOptions("POST", key, bodyData);
}

export async function makePostRequestForResumePdf(formData) {
    const path = getApiPath('resumepdf');
    return await fetch(path, {
        method: 'POST',
        body: formData,
      })
      .then(response => response.json())
      .then(data => console.log('Upload success:', data))
      .catch(error => console.error('Upload error:', error));
}

// TODO: Implement these methods on the FE and BE.
// export async function makePutRequest(key, sqlData) {
//     return await fetchWithOptions("PUT", key, sqlData);
// }

// export async function makeDeleteRequest(key, sqlData) {
//     return await fetchWithOptions("DELETE", key, sqlData);
// }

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

    const apiResponse = await fetch(path, {
        method: method,
        headers: {
            "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8"
        },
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
