import axios from 'axios';
import type { UserResponse } from './generated';

const TOKEN_KEY = 'eduhub.accessToken';
const USER_KEY = 'eduhub.user';

/** 토큰 보관소 (localStorage). 새로고침해도 로그인이 유지된다 (NFR-03, D-15) */
export const tokenStore = {
  get: (): string | null => localStorage.getItem(TOKEN_KEY),
  user: (): UserResponse | null => {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as UserResponse;
    } catch {
      return null;
    }
  },
  save: (token: string, user: UserResponse) => {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  },
  saveUser: (user: UserResponse) => localStorage.setItem(USER_KEY, JSON.stringify(user)),
  clear: () => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  },
};

/** 로그인이 필요하다는 신호. AuthContext가 듣고 로그인 화면으로 보낸다 */
export const UNAUTHORIZED_EVENT = 'eduhub:unauthorized';

/** 로그인 요청 자체의 401(사번·비밀번호 틀림)은 "만료"가 아니므로 신호를 보내지 않는다 */
const LOGIN_URL = '/api/auth/login';

/**
 * 모든 API 호출이 쓰는 Axios 인스턴스. 생성된 *Api 클래스의 세 번째 인자로 넘긴다 (src/index.ts에서만). shell과 remote가 이 패키지를 singleton으로 공유하므로 한 벌만 있다.
 *
 * 토큰 첨부와 401 처리를 여기 한 곳에서 한다. 403(권한 없음)은 로그아웃하지 않는다.
 */
export const http = axios.create();

http.interceptors.request.use((config) => {
  const token = tokenStore.get();
  if (token) {
    config.headers.set('Authorization', `Bearer ${token}`);
  }
  return config;
});

http.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    const status = (error as { response?: { status?: number } })?.response?.status;
    const url = (error as { config?: { url?: string } })?.config?.url ?? '';
    if (status === 401 && !url.endsWith(LOGIN_URL)) {
      tokenStore.clear();
      window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
    }
    return Promise.reject(error);
  },
);

/** 실패 응답(ProblemDetail)의 상태 코드, code, detail을 꺼낸다 */
export function problemOf(e: unknown): { status?: number; code?: string; detail?: string } {
  const response = (e as { response?: { status?: number; data?: { code?: string; detail?: string } } })
    ?.response;
  return { status: response?.status, code: response?.data?.code, detail: response?.data?.detail };
}
