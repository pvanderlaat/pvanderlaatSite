import GlobalData from "../globalData/GlobalData";

function getApiPath(key) {
    return (process.env.NODE_ENV == "development" ? "http://localhost:8080" : "") + "/api/" + key;
}

export async function makePostRequest(key, sqlData) {
    return await fetchWithOptions("POST", key, sqlData);
}

// TODO: Implement these methods on the FE and BE.
// export async function makePutRequest(key, sqlData) {
//     return await fetchWithOptions("PUT", key, sqlData);
// }

// export async function makeDeleteRequest(key, sqlData) {
//     return await fetchWithOptions("DELETE", key, sqlData);
// }

async function fetchWithOptions(method, key, sqlQuery) {
    const path = getApiPath(key);

    // Send form-encoded body so ApiController.java can read the "sql" or "sqlQuery" param
    const bodyParams = new URLSearchParams();
    // assume sqlData is a string containing the SQL to execute
    bodyParams.append("sqlQuery", sqlQuery);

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
