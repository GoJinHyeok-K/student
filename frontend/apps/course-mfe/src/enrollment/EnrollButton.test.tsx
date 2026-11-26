import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { enrollmentApi } from '../api/clients';
import { EnrollButton } from './EnrollButton';

jest.mock('../auth/AuthContext', () => ({ useAuth: jest.fn() }));
jest.mock('../api/clients', () => ({ enrollmentApi: { enroll: jest.fn() } }));
const mockUseAuth = useAuth as jest.Mock;
const enroll = enrollmentApi.enroll as jest.Mock;

const loggedIn = { user: { employeeId: 1, name: '김사원', role: 'EMPLOYEE' }, isAdmin: false };

function renderButton(onEnrolled = jest.fn()) {
  render(
    <MemoryRouter>
      <EnrollButton sessionId={7} onEnrolled={onEnrolled} />
    </MemoryRouter>,
  );
  return onEnrolled;
}

beforeEach(() => enroll.mockReset());

test('로그인하지 않았으면 신청 대신 로그인 링크를 보여 준다', () => {
  mockUseAuth.mockReturnValue({ user: null, isAdmin: false });

  renderButton();

  expect(screen.getByRole('link', { name: '로그인 후 신청' })).toHaveAttribute('href', '/login');
  expect(screen.queryByRole('button', { name: '신청' })).not.toBeInTheDocument();
});

test('신청에 성공하면 확정 안내를 보여 주고 onEnrolled를 부른다', async () => {
  mockUseAuth.mockReturnValue(loggedIn);
  enroll.mockResolvedValue({ data: { id: 1, sessionId: 7, status: 'CONFIRMED' } });

  const onEnrolled = renderButton();
  fireEvent.click(screen.getByRole('button', { name: '신청' }));

  expect(await screen.findByText('신청이 확정되었습니다.')).toBeInTheDocument();
  expect(enroll).toHaveBeenCalledWith(7);
  expect(onEnrolled).toHaveBeenCalled();
});

test('409는 code에 맞는 안내를 보여 준다 (이미 신청, 정원 마감)', async () => {
  mockUseAuth.mockReturnValue(loggedIn);
  enroll.mockRejectedValueOnce({ response: { status: 409, data: { code: 'ALREADY_ENROLLED' } } });
  enroll.mockRejectedValueOnce({ response: { status: 409, data: { code: 'SESSION_FULL' } } });

  const onEnrolled = renderButton();
  fireEvent.click(screen.getByRole('button', { name: '신청' }));
  expect(await screen.findByText('이미 신청한 회차입니다.')).toBeInTheDocument();

  fireEvent.click(screen.getByRole('button', { name: '신청' }));
  expect(await screen.findByText('정원과 대기 인원이 모두 찼습니다.')).toBeInTheDocument();
  expect(onEnrolled).not.toHaveBeenCalled();
});

test('정원이 차서 대기로 등록되면 대기 순번을 알려 준다 (FR-05)', async () => {
  mockUseAuth.mockReturnValue(loggedIn);
  enroll.mockResolvedValue({ data: { id: 2, sessionId: 7, status: 'WAITING', waitingNo: 1 } });

  renderButton();
  fireEvent.click(screen.getByRole('button', { name: '신청' }));

  expect(await screen.findByText('대기 1번으로 등록되었습니다.')).toBeInTheDocument();
});
