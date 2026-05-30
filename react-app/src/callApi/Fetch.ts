import GlobalData from "../globalData/GlobalData";

export function getApiPath(key: string): string {
    return (process.env.NODE_ENV === "development" ? "http://localhost:8080" : "") + "/api/" + key;
}

export async function makePostRequest(key: string, bodyData: Record<string, unknown>): Promise<any> {
    return await fetchWithOptions("POST", key, bodyData);
}

export async function makePostRequestForResumePdf(formData: FormData): Promise<void> {
    const path = getApiPath('resumepdf');
    const headers: Record<string, string> = {};

    const bearerToken = GlobalData.getBearerToken();
    if (bearerToken) {
        headers["Authorization"] = `Bearer ${bearerToken}`;
    }

    await fetch(path, {
        method: 'POST',
        headers,
        body: formData,
    })
        .then(response => response.json())
        .then(data => console.log('Upload success:', data))
        .catch(error => console.error('Upload error:', error));
}

export async function makePostRequestForProjectImage(formData: FormData, projectId: string | number): Promise<any> {
    const path = getApiPath('projectImage');
    const headers: Record<string, string> = {};

    const bearerToken = GlobalData.getBearerToken();
    if (bearerToken) {
        headers["Authorization"] = `Bearer ${bearerToken}`;
    }

    formData.append('project_id', String(projectId));

    return await fetch(path, {
        method: 'POST',
        headers,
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

export async function makeGetForResumePdf(): Promise<Blob> {
    const path = getApiPath('resumepdf');
    const response = await fetch(path);
    if (!response.ok) {
        throw new Error('Network response was not ok');
    }
    return response.blob();
}

export async function makeAuthPost(password: string): Promise<any> {
    return await fetchWithOptions("POST", "auth", { password });
}

async function fetchWithOptions(method: string, key: string, bodyData: Record<string, unknown>): Promise<any> {
    const path = getApiPath(key);

    const bodyParams = new URLSearchParams();
    Object.keys(bodyData).forEach(k => {
        const val = bodyData[k];
        if (val !== undefined && val !== null) {
            bodyParams.append(k, String(val));
        }
    });

    const headers: Record<string, string> = {
        "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8"
    };

    if (method === "POST") {
        const bearerToken = GlobalData.getBearerToken();
        if (bearerToken) {
            headers["Authorization"] = `Bearer ${bearerToken}`;
        }
    }

    const apiResponse = await fetch(path, {
        method,
        headers,
        body: bodyParams.toString()
    });

    let data: Record<string, any> | null = null;
    try {
        data = await apiResponse.json();
        if (data && typeof data === "object") {
            GlobalData.storeToGlobalData(data, key);
        }
    } catch (e) {
        data = null;
    }

    return data?.[key] ?? null;
}

export async function makeGetRequest(key: string): Promise<any> {
    const path = getApiPath(key);
    const dataApiResponse = await fetch(path);
    const data = await dataApiResponse.json();
    GlobalData.storeToGlobalData(data, key);
    return data[key];
}
