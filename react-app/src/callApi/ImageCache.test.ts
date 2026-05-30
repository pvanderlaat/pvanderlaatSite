import { getCachedImageUrl, lookupCachedImageUrl } from './ImageCache';

// ImageCache uses a module-level Map that persists across tests in this file.
// Each test uses a unique URL to avoid cross-test cache collisions.

beforeEach(() => {
    global.fetch = jest.fn();
    global.URL.createObjectURL = jest.fn();
    jest.clearAllMocks();
});

describe('lookupCachedImageUrl', () => {
    test('returns null for a URL that has never been fetched', () => {
        expect(lookupCachedImageUrl('https://example.com/never-fetched.jpg')).toBeNull();
    });
});

describe('getCachedImageUrl', () => {
    test('fetches the image, creates a blob URL, and returns it', async () => {
        const mockBlob = new Blob(['data'], { type: 'image/jpeg' });
        (global.fetch as jest.Mock).mockResolvedValue({ ok: true, blob: jest.fn().mockResolvedValue(mockBlob) });
        (URL.createObjectURL as jest.Mock).mockReturnValue('blob:http://localhost/img-a');

        const result = await getCachedImageUrl('https://example.com/img-a.jpg');

        expect(global.fetch).toHaveBeenCalledWith('https://example.com/img-a.jpg');
        expect(URL.createObjectURL).toHaveBeenCalledWith(mockBlob);
        expect(result).toBe('blob:http://localhost/img-a');
    });

    test('returns the cached blob URL on a second call without re-fetching', async () => {
        (global.fetch as jest.Mock).mockResolvedValue({ ok: true, blob: jest.fn().mockResolvedValue(new Blob()) });
        (URL.createObjectURL as jest.Mock).mockReturnValue('blob:http://localhost/img-b');

        const first = await getCachedImageUrl('https://example.com/img-b.jpg');
        (global.fetch as jest.Mock).mockClear();
        const second = await getCachedImageUrl('https://example.com/img-b.jpg');

        expect(global.fetch).not.toHaveBeenCalled();
        expect(second).toBe(first);
    });

    test('lookupCachedImageUrl returns the blob URL after a successful fetch', async () => {
        (global.fetch as jest.Mock).mockResolvedValue({ ok: true, blob: jest.fn().mockResolvedValue(new Blob()) });
        (URL.createObjectURL as jest.Mock).mockReturnValue('blob:http://localhost/img-c');

        await getCachedImageUrl('https://example.com/img-c.jpg');

        expect(lookupCachedImageUrl('https://example.com/img-c.jpg')).toBe('blob:http://localhost/img-c');
    });

    test('rejects when the fetch response is not ok', async () => {
        (global.fetch as jest.Mock).mockResolvedValue({ ok: false, status: 404 });

        await expect(getCachedImageUrl('https://example.com/missing.jpg')).rejects.toThrow(
            'Failed to fetch image: 404'
        );
    });
});
