import GlobalData from "../globalData/GlobalData";

export function getApiPath(key: string): string {
    return (process.env.NODE_ENV === "development" ? "http://localhost:8080" : "") + "/api/" + key;
}

export async function makePostRequest(key: string, bodyData: Record<string, unknown>): Promise<any> {
    return await fetchWithOptions("POST", key, bodyData);
}

export async function makePostRequestForResumePdf(formData: FormData): Promise<void> {
    const path = getApiPath('resumepdf');

    await fetch(path, {
        method: 'POST',
        credentials: 'include',
        body: formData,
    })
        .then(response => response.json())
        .then(data => console.log('Upload success:', data))
        .catch(error => console.error('Upload error:', error));
}

export async function makePostRequestForProjectImage(formData: FormData, projectId: string | number): Promise<any> {
    const path = getApiPath('projectImage');

    formData.append('project_id', String(projectId));

    return await fetch(path, {
        method: 'POST',
        credentials: 'include',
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

/** Signs in. On success the server sets the session cookie and this returns true. */
export async function makeAuthPost(password: string): Promise<any> {
    return await fetchWithOptions("POST", "auth", { password });
}

/** Signs out: the server ends the session and deletes the cookie. */
export async function makeLogoutPost(): Promise<void> {
    await fetchWithOptions("POST", "logout", {});
}

/** Asks the server whether this browser's session cookie is valid. */
export async function getAuthStatus(): Promise<boolean> {
    const response = await fetch(getApiPath('authStatus'), { credentials: 'include' });
    const data = await response.json();
    return data?.authStatus === true;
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

    // The admin session rides along in its HttpOnly cookie. 'include' also sends it from the
    // React dev server, which calls the API on another port.
    const apiResponse = await fetch(path, {
        method,
        headers,
        credentials: 'include',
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
