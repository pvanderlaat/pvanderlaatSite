const imageCache = new Map<string, string>();

export function lookupCachedImageUrl(url: string): string | null {
    return imageCache.get(url) ?? null;
}

export async function getCachedImageUrl(url: string): Promise<string> {
    const cached = imageCache.get(url);
    if (cached) return cached;

    const response = await fetch(url);
    if (!response.ok) throw new Error(`Failed to fetch image: ${response.status}`);
    const blob = await response.blob();
    const objectUrl = URL.createObjectURL(blob);
    imageCache.set(url, objectUrl);
    return objectUrl;
}
