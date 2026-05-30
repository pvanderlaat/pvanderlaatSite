import { getApiPath, makeGetRequest, makePostRequest, makeAuthPost } from './Fetch';
import GlobalData from '../globalData/GlobalData';

jest.mock('../globalData/GlobalData', () => ({
    __esModule: true,
    default: {
        getBearerToken: jest.fn(() => undefined),
        storeToGlobalData: jest.fn(),
    },
}));

const mockedGlobalData = GlobalData as any;

beforeEach(() => {
    jest.clearAllMocks();
    global.fetch = jest.fn();
});

describe('getApiPath', () => {
    test('returns a relative /api path in non-development environments', () => {
        expect(getApiPath('resume')).toBe('/api/resume');
    });

    test('includes different keys in the path', () => {
        expect(getApiPath('projects')).toBe('/api/projects');
        expect(getApiPath('auth')).toBe('/api/auth');
    });
});

describe('makeGetRequest', () => {
    test('fetches the correct URL and returns data[key]', async () => {
        const mockData = { resume: { name: 'Phillip', title: 'Engineer' } };
        (global.fetch as jest.Mock).mockResolvedValue({
            json: jest.fn().mockResolvedValue(mockData),
            ok: true,
        });

        const result = await makeGetRequest('resume');

        expect(global.fetch).toHaveBeenCalledWith('/api/resume');
        expect(result).toEqual(mockData.resume);
        expect(mockedGlobalData.storeToGlobalData).toHaveBeenCalledWith(mockData, 'resume');
    });
});

describe('makePostRequest', () => {
    test('sends a POST with form-encoded body and returns data[key]', async () => {
        const mockData = { resume: { name: 'Updated' } };
        (global.fetch as jest.Mock).mockResolvedValue({
            json: jest.fn().mockResolvedValue(mockData),
            ok: true,
        });

        const result = await makePostRequest('resume', {
            operation: 'update',
            table: 'resume',
            field: 'title',
            value: 'New Title',
            idField: 'resume_id',
            idValue: '1',
        });

        const callArgs = (global.fetch as jest.Mock).mock.calls[0];
        expect(callArgs[0]).toBe('/api/resume');
        expect(callArgs[1].method).toBe('POST');
        expect(callArgs[1].headers['Content-Type']).toContain('application/x-www-form-urlencoded');
        expect(result).toEqual(mockData.resume);
    });

    test('attaches Authorization header when bearer token is present', async () => {
        mockedGlobalData.getBearerToken.mockReturnValue('mytoken');
        (global.fetch as jest.Mock).mockResolvedValue({
            json: jest.fn().mockResolvedValue({ auth: 'tok' }),
            ok: true,
        });

        await makePostRequest('auth', { password: 'pw' });

        const callArgs = (global.fetch as jest.Mock).mock.calls[0];
        expect(callArgs[1].headers['Authorization']).toBe('Bearer mytoken');
    });
});

describe('makeAuthPost', () => {
    test('posts to the auth endpoint and returns the token', async () => {
        const mockData = { auth: 'token-abc' };
        (global.fetch as jest.Mock).mockResolvedValue({
            json: jest.fn().mockResolvedValue(mockData),
            ok: true,
        });

        const result = await makeAuthPost('mypassword');

        const callArgs = (global.fetch as jest.Mock).mock.calls[0];
        expect(callArgs[0]).toBe('/api/auth');
        expect(result).toBe('token-abc');
    });
});
