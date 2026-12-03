import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { authApi, tokenStore, UNAUTHORIZED_EVENT } from '@eduhub/api-client';
import { AuthProvider } from './AuthContext';
import { LoginPage } from './LoginPage';
import { RequireAuth } from './RequireAuth';

// api-client의 토큰 처리(tokenStore 등)는 진짜를 쓰고, 서버를 부르는 authApi만 바꾼다
jest.mock('@eduhub/api-client', () => ({
  ...jest.requireActual('@eduhub/api-client'),
  authApi: { login: jest.fn(), getMe: jest.fn() },
}));
const login = authApi.login as jest.Mock;
const getMe = authApi.getMe as jest.Mock;

const employee = { employeeId: 1, employeeNo: 'E1001', name: '김사원', role: 'EMPLOYEE' };

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>;
}

function renderApp(initial: string) {
  return render(
    <MemoryRouter initialEntries={[initial]}>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route
            path="/my/enrollments"
            element={
              <RequireAuth>
                <p>내 신청 내역 화면</p>
              </RequireAuth>
            }
          />
          <Route
            path="/admin/courses"
            element={
              <RequireAuth admin>
                <p>관리 화면</p>
              </RequireAuth>
            }
          />
        </Routes>
        <Where />
      </AuthProvider>
    </MemoryRouter>,
  );
}

function submitLogin(employeeNo: string, password: string) {
  fireEvent.change(screen.getByLabelText(/사번/), { target: { value: employeeNo } });
  fireEvent.change(screen.getByLabelText(/비밀번호/), { target: { value: password } });
  fireEvent.click(screen.getByRole('button', { name: '로그인' }));
}

beforeEach(() => {
  localStorage.clear();
  login.mockReset();
  getMe.mockReset();
  getMe.mockResolvedValue({ data: employee });
});

test('로그인하지 않고 보호 화면에 가면 로그인 화면으로, 로그인하면 원래 가려던 화면으로 돌아간다', async () => {
  login.mockResolvedValue({ data: { accessToken: 'tok', expiresIn: 3600, user: employee } });

  renderApp('/my/enrollments');
  expect(screen.getByTestId('where')).toHaveTextContent('/login');

  submitLogin('E1001', 'pw');

  expect(await screen.findByText('내 신청 내역 화면')).toBeInTheDocument();
  expect(login).toHaveBeenCalledWith({ employeeNo: 'E1001', password: 'pw' });
  expect(tokenStore.get()).toBe('tok');
});

test('로그인 실패(401)는 어느 쪽이 틀렸는지 말하지 않는 문구를 보여 준다', async () => {
  login.mockRejectedValue({ response: { status: 401 } });

  renderApp('/login');
  submitLogin('E1001', 'wrong');

  expect(await screen.findByText('사번 또는 비밀번호가 올바르지 않습니다.')).toBeInTheDocument();
  expect(tokenStore.get()).toBeNull();
});

test('401 신호가 두 번 와도 원래 가려던 곳을 유지하고, 만료 안내를 보여 준다', async () => {
  tokenStore.save('tok', employee as never);
  login.mockResolvedValue({ data: { accessToken: 'tok2', expiresIn: 3600, user: employee } });

  renderApp('/my/enrollments');
  expect(screen.getByText('내 신청 내역 화면')).toBeInTheDocument();

  act(() => {
    window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
    window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
  });

  expect(screen.getByTestId('where')).toHaveTextContent('/login');
  expect(screen.getByText('로그인이 만료되었습니다. 다시 로그인해 주세요.')).toBeInTheDocument();

  submitLogin('E1001', 'pw');
  await waitFor(() => expect(screen.getByTestId('where')).toHaveTextContent('/my/enrollments'));
});

test('관리자 화면은 사원에게 안내만 보여 주고 로그아웃시키지 않는다', () => {
  tokenStore.save('tok', employee as never);

  renderApp('/admin/courses');

  expect(screen.getByText('관리자만 사용할 수 있는 화면입니다.')).toBeInTheDocument();
  expect(screen.queryByText('관리 화면')).not.toBeInTheDocument();
  expect(tokenStore.get()).toBe('tok');
});
