import GlobalData from "../globalData/GlobalData";

export async function makeRequest(key) {
    let path = (process.env.NODE_ENV == "development" ? "http://localhost:8080/" : "") + "api/" + key;
    const resumeDataApiResponse = await fetch(path);
    const data = await resumeDataApiResponse.json();
    GlobalData.storeToGlobalData(data, key);
    return data[key];
}
