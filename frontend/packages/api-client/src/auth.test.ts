import { AxiosError, AxiosHeaders, type InternalAxiosRequestConfig } from 'axios';
import { http, tokenStore, UNAUTHORIZED_EVENT } from './http';

// 실제 네트워크 대신 adapter를 바꿔 요청을 가로챈다
let lastConfig: InternalAxiosRequestConfig | undefined;
function respondWith(status: number) {
  http.defaults.adapter = async (config) => {
    lastConfig = config;
    const response = { data: {}, status, statusText: '', headers: {}, config };
    if (status >= 400) {
      throw new AxiosError('fail', String(status), config, undefined, response);
    }
    return response;
  };
}

const user = { employeeId: 1, employeeNo: 'E1001', name: '김사원', role: 'EMPLOYEE' as const };

beforeEach(() => {
  localStorage.clear();
  lastConfig = undefined;
});

test('토큰이 있으면 Authorization: Bearer 헤더를 붙인다', async () => {
  tokenStore.save('abc', user);
  respondWith(200);

  await http.get('/api/me');

  expect(AxiosHeaders.from(lastConfig!.headers).get('Authorization')).toBe('Bearer abc');
});

test('토큰이 없으면 Authorization 헤더가 없다', async () => {
  respondWith(200);

  await http.get('/api/v1/courses');

  expect(AxiosHeaders.from(lastConfig!.headers).has('Authorization')).toBe(false);
});

test('401이면 토큰을 지우고 eduhub:unauthorized 신호를 보낸다', async () => {
  tokenStore.save('expired', user);
  respondWith(401);
  const listener = jest.fn();
  window.addEventListener(UNAUTHORIZED_EVENT, listener);

  await expect(http.get('/api/me')).rejects.toBeInstanceOf(AxiosError);

  expect(tokenStore.get()).toBeNull();
  expect(tokenStore.user()).toBeNull();
  expect(listener).toHaveBeenCalledTimes(1);
  window.removeEventListener(UNAUTHORIZED_EVENT, listener);
});

test('403(권한 없음)과 로그인 실패 401은 로그아웃시키지 않는다', async () => {
  tokenStore.save('abc', user);
  const listener = jest.fn();
  window.addEventListener(UNAUTHORIZED_EVENT, listener);

  respondWith(403);
  await expect(http.get('/api/admin/sessions/1/roster')).rejects.toBeInstanceOf(AxiosError);
  respondWith(401);
  await expect(http.post('/api/auth/login', {})).rejects.toBeInstanceOf(AxiosError);

  expect(tokenStore.get()).toBe('abc');
  expect(listener).not.toHaveBeenCalled();
  window.removeEventListener(UNAUTHORIZED_EVENT, listener);
});
