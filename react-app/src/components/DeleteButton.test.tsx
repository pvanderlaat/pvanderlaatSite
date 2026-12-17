import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { DeleteButton } from './DeleteButton';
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

describe('DeleteButton', () => {
    test('renders nothing when signed out', () => {
        mockedIsSignedIn.mockReturnValue(false);
        const { container } = render(
            <DeleteButton endpoint="projects" table="projects" idField="project_id" idValue={1} />
        );
        expect(container.firstChild).toBeNull();
    });

    test('renders the - button when signed in', () => {
        mockedIsSignedIn.mockReturnValue(true);
        render(
            <DeleteButton endpoint="projects" table="projects" idField="project_id" idValue={1} />
        );
        expect(screen.getByRole('button')).toBeInTheDocument();
        expect(screen.getByText('-')).toBeInTheDocument();
    });

    test('calls makePostRequest with correct params on click', async () => {
        mockedIsSignedIn.mockReturnValue(true);
        mockedMakePostRequest.mockResolvedValue([]);

        render(
            <DeleteButton
                endpoint="projects"
                table="projects"
                idField="project_id"
                idValue={5}
                idField2="technology_name"
                idValue2="React"
            />
        );

        fireEvent.click(screen.getByRole('button'));

        await waitFor(() => {
            expect(mockedMakePostRequest).toHaveBeenCalledWith('projects', {
                operation: 'delete',
                table: 'projects',
                idField: 'project_id',
                idValue: 5,
                idField2: 'technology_name',
                idValue2: 'React',
            });
        });
    });

    test('calls onSuccess with the result after a successful request', async () => {
        mockedIsSignedIn.mockReturnValue(true);
        const returnedData = [{ project_id: 1 }];
        mockedMakePostRequest.mockResolvedValue(returnedData);
        const onSuccess = jest.fn();

        render(
            <DeleteButton
                endpoint="projects"
                table="projects"
                idField="project_id"
                idValue={1}
                onSuccess={onSuccess}
            />
        );
        fireEvent.click(screen.getByRole('button'));

        await waitFor(() => expect(onSuccess).toHaveBeenCalledWith(returnedData));
    });
});
