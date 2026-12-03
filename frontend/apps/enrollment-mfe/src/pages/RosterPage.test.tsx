import { fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { enrollmentAdminApi } from '../api/clients';
import { RosterPage } from './RosterPage';

jest.mock('../api/clients', () => ({
  enrollmentAdminApi: { getRoster: jest.fn(), completeEnrollments: jest.fn() },
}));
const getRoster = enrollmentAdminApi.getRoster as jest.Mock;
const completeEnrollments = enrollmentAdminApi.completeEnrollments as jest.Mock;

const roster = (kimStatus = 'CONFIRMED') => ({
  data: {
    sessionId: 4,
    courseId: 3,
    courseTitle: 'Git 협업 기초',
    startDate: '2026-11-23',
    place: '본관 2층',
    capacity: 10,
    confirmed: [
      { enrollmentId: 1, employeeId: 1, employeeNo: 'E1001', name: '김사원', department: '개발1팀', status: kimStatus },
      { enrollmentId: 2, employeeId: 2, employeeNo: 'E1002', name: '이사원', department: '개발2팀', status: 'CONFIRMED' },
    ],
    waiting: [{ enrollmentId: 3, employeeId: 5, employeeNo: 'E1005', name: '최사원', status: 'WAITING', waitingNo: 1 }],
  },
});

function renderPage() {
  render(
    <MemoryRouter>
      <RosterPage sessionId={4} />
    </MemoryRouter>,
  );
}

beforeEach(() => {
  getRoster.mockReset();
  completeEnrollments.mockReset();
});

test('명단: 과정명·시작일, 확정자(이름·사번)와 대기자(대기 순번)를 보여 준다', async () => {
  getRoster.mockResolvedValue(roster());

  renderPage();

  expect(await screen.findByRole('heading', { name: 'Git 협업 기초 명단' })).toBeInTheDocument();
  const confirmed = screen.getByRole('table', { name: '확정자' });
  expect(within(confirmed).getByText('김사원')).toBeInTheDocument();
  expect(within(confirmed).getByText('E1002')).toBeInTheDocument();
  expect(within(screen.getByRole('table', { name: '대기자' })).getByText('대기 1번')).toBeInTheDocument();
  expect(getRoster).toHaveBeenCalledWith(4);
});

test('수료 처리: 선택한 사원을 보내고, 처리 수와 처리하지 않은 사원·사유를 보여 준다', async () => {
  getRoster.mockResolvedValueOnce(roster()).mockResolvedValueOnce(roster('COMPLETED'));
  completeEnrollments.mockResolvedValue({
    data: { completed: [1], failed: [{ employeeId: 2, reason: '취소된 신청' }] },
  });

  renderPage();
  fireEvent.click(await screen.findByLabelText('김사원 선택'));
  fireEvent.click(screen.getByLabelText('이사원 선택'));
  fireEvent.click(screen.getByRole('button', { name: '선택한 2명 수료 처리' }));

  expect(await screen.findByText(/1명을 수료 처리했습니다/)).toBeInTheDocument();
  expect(screen.getByText('이사원(E1002): 취소된 신청')).toBeInTheDocument();
  expect(completeEnrollments).toHaveBeenCalledWith(4, { employeeIds: [1, 2] });
  expect(await screen.findByLabelText('김사원 선택')).toBeDisabled();
});

test('수료 처리 409(시작 전)는 서버가 준 이유를, 명단 403은 관리자 안내를 보여 준다', async () => {
  getRoster.mockResolvedValue(roster());
  completeEnrollments.mockRejectedValue({
    response: { status: 409, data: { code: 'SESSION_NOT_STARTED', detail: '회차 시작일(2026-12-10) 전에는 수료 처리할 수 없습니다' } },
  });

  renderPage();
  fireEvent.click(await screen.findByLabelText('김사원 선택'));
  fireEvent.click(screen.getByRole('button', { name: '선택한 1명 수료 처리' }));
  expect(await screen.findByText('회차 시작일(2026-12-10) 전에는 수료 처리할 수 없습니다')).toBeInTheDocument();
});

test('명단을 볼 권한이 없으면(403) 관리자 안내를 보여 준다', async () => {
  getRoster.mockRejectedValue({ response: { status: 403 } });

  renderPage();

  expect(await screen.findByText('관리자만 볼 수 있습니다.')).toBeInTheDocument();
});
