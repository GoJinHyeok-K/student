import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { myEnrollmentApi } from '../api/clients';
import { MyEnrollmentsPage } from './MyEnrollmentsPage';

jest.mock('../api/clients', () => ({ myEnrollmentApi: { getMyEnrollments: jest.fn() } }));
const getMyEnrollments = myEnrollmentApi.getMyEnrollments as jest.Mock;

beforeEach(() => getMyEnrollments.mockReset());

test('내 신청 내역을 보여 주고, 대기는 대기 순번으로 표시한다', async () => {
  getMyEnrollments.mockResolvedValue({
    data: [
      { enrollmentId: 2, courseId: 3, courseTitle: 'JPA 실전', startDate: '2026-12-14', place: '온라인', status: 'WAITING', waitingNo: 2, enrolledAt: '2026-11-20T09:00:00+09:00' },
      { enrollmentId: 1, courseId: 1, courseTitle: 'Git 협업 기초', startDate: '2026-11-23', place: '본관', status: 'COMPLETED', enrolledAt: '2026-11-01T09:00:00+09:00' },
    ],
  });

  render(
    <MemoryRouter>
      <MyEnrollmentsPage />
    </MemoryRouter>,
  );

  const rows = within(await screen.findByRole('table', { name: '내 신청 내역' })).getAllByRole('row');
  expect(rows[1]).toHaveTextContent('JPA 실전');
  expect(rows[1]).toHaveTextContent('대기 2번');
  expect(rows[2]).toHaveTextContent('수료');
  expect(within(rows[1]).getByRole('link', { name: 'JPA 실전' })).toHaveAttribute('href', '/courses/3');
  expect(getMyEnrollments).toHaveBeenLastCalledWith(undefined);
  await waitFor(() => expect(screen.queryByRole('progressbar')).not.toBeInTheDocument());
});

test('상태 필터를 고르면 그 상태로 다시 조회한다', async () => {
  getMyEnrollments.mockResolvedValue({ data: [] });

  render(
    <MemoryRouter>
      <MyEnrollmentsPage />
    </MemoryRouter>,
  );
  expect(await screen.findByText('신청 내역이 없습니다')).toBeInTheDocument();

  fireEvent.click(screen.getByRole('button', { name: '수료' }));

  expect(getMyEnrollments).toHaveBeenLastCalledWith('COMPLETED');
  expect(await screen.findByText('신청 내역이 없습니다')).toBeInTheDocument();
});
