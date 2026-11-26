import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { enrollmentApi, myEnrollmentApi } from '../api/clients';
import { MyEnrollmentsPage } from './MyEnrollmentsPage';

jest.mock('../api/clients', () => ({
  myEnrollmentApi: { getMyEnrollments: jest.fn() },
  enrollmentApi: { cancelEnrollment: jest.fn() },
}));
const getMyEnrollments = myEnrollmentApi.getMyEnrollments as jest.Mock;
const cancelEnrollment = enrollmentApi.cancelEnrollment as jest.Mock;

beforeEach(() => {
  getMyEnrollments.mockReset();
  cancelEnrollment.mockReset();
});

const confirmedRow = {
  enrollmentId: 5,
  courseId: 1,
  courseTitle: 'Spring Boot 입문',
  startDate: '2026-12-07',
  place: '본관 3층',
  status: 'CONFIRMED',
  enrolledAt: '2026-11-26T09:00:00+09:00',
};

test('확정·대기는 확인 후 취소하고 목록을 다시 불러온다. 취소·수료 줄에는 취소 버튼이 없다', async () => {
  getMyEnrollments
    .mockResolvedValueOnce({
      data: [confirmedRow, { ...confirmedRow, enrollmentId: 6, courseTitle: 'Git 협업 기초', status: 'COMPLETED' }],
    })
    .mockResolvedValueOnce({ data: [{ ...confirmedRow, status: 'CANCELLED' }] });
  cancelEnrollment.mockResolvedValue({ status: 204 });

  render(
    <MemoryRouter>
      <MyEnrollmentsPage />
    </MemoryRouter>,
  );

  fireEvent.click(await screen.findByRole('button', { name: 'Spring Boot 입문 신청 취소' }));
  expect(screen.queryByRole('button', { name: 'Git 협업 기초 신청 취소' })).not.toBeInTheDocument();
  fireEvent.click(screen.getByRole('button', { name: '신청 취소' }));

  expect(await screen.findByText('Spring Boot 입문 신청을 취소했습니다.')).toBeInTheDocument();
  expect(cancelEnrollment).toHaveBeenCalledWith(5);
  await waitFor(() => expect(getMyEnrollments).toHaveBeenCalledTimes(2));
  const table = await screen.findByRole('table', { name: '내 신청 내역' });
  expect(await within(table).findByText('취소')).toBeInTheDocument();
  expect(within(table).queryByRole('button', { name: /신청 취소/ })).not.toBeInTheDocument();
});

test('취소 기한이 지나면(409 CANCEL_CLOSED) 서버가 준 이유를 창에 보여 준다', async () => {
  getMyEnrollments.mockResolvedValue({ data: [confirmedRow] });
  cancelEnrollment.mockRejectedValue({
    response: { status: 409, data: { code: 'CANCEL_CLOSED', detail: '회차 시작일(2026-12-07) 전날까지만 취소할 수 있습니다' } },
  });

  render(
    <MemoryRouter>
      <MyEnrollmentsPage />
    </MemoryRouter>,
  );
  fireEvent.click(await screen.findByRole('button', { name: 'Spring Boot 입문 신청 취소' }));
  fireEvent.click(screen.getByRole('button', { name: '신청 취소' }));

  expect(await screen.findByText('회차 시작일(2026-12-07) 전날까지만 취소할 수 있습니다')).toBeInTheDocument();
});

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
