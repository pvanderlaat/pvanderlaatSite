import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { AddButton } from './AddButton';
import { makePostRequest } from '../callApi/Fetch';
import GlobalData from '../globalData/GlobalData';

jest.mock('../callApi/Fetch', () => ({
    makePostRequest: jest.fn(),
}));

jest.mock('../globalData/GlobalData', () => ({
    __esModule: true,
    default: {
        isSignedIn: jest.fn(),
    },
}));

const mockedIsSignedIn = GlobalData.isSignedIn as jest.Mock;
const mockedMakePostRequest = makePostRequest as jest.Mock;

beforeEach(() => {
    jest.clearAllMocks();
});

describe('AddButton', () => {
    test('renders nothing when signed out', () => {
        mockedIsSignedIn.mockReturnValue(false);
        const { container } = render(<AddButton endpoint="projects" table="projects" />);
        expect(container.firstChild).toBeNull();
    });

    test('renders the + button when signed in', () => {
        mockedIsSignedIn.mockReturnValue(true);
        render(<AddButton endpoint="projects" table="projects" />);
        expect(screen.getByRole('button')).toBeInTheDocument();
        expect(screen.getByText('+')).toBeInTheDocument();
    });

    test('calls makePostRequest with correct params on click', async () => {
        mockedIsSignedIn.mockReturnValue(true);
        mockedMakePostRequest.mockResolvedValue([]);
        const onSuccess = jest.fn();

        render(
            <AddButton
                endpoint="projects"
                table="projects"
                idField="project_id"
                idValue={1}
                onSuccess={onSuccess}
            />
        );

        fireEvent.click(screen.getByRole('button'));

        await waitFor(() => {
            expect(mockedMakePostRequest).toHaveBeenCalledWith('projects', {
                operation: 'insert',
                table: 'projects',
                idField: 'project_id',
                idValue: 1,
            });
        });
    });

    test('calls onSuccess with the result after a successful request', async () => {
        mockedIsSignedIn.mockReturnValue(true);
        const returnedData = [{ project_id: 2 }];
        mockedMakePostRequest.mockResolvedValue(returnedData);
        const onSuccess = jest.fn();

        render(<AddButton endpoint="projects" table="projects" onSuccess={onSuccess} />);
        fireEvent.click(screen.getByRole('button'));

        await waitFor(() => expect(onSuccess).toHaveBeenCalledWith(returnedData));
    });

    test('calls onStart before the request when provided', async () => {
        mockedIsSignedIn.mockReturnValue(true);
        mockedMakePostRequest.mockResolvedValue([]);
        const onStart = jest.fn();

        render(<AddButton endpoint="projects" table="projects" onStart={onStart} />);
        fireEvent.click(screen.getByRole('button'));

        await waitFor(() => expect(onStart).toHaveBeenCalled());
    });
});
