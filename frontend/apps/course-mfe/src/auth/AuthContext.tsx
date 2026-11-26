import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { useLocation, useNavigate, type Location } from 'react-router-dom';
import type { UserResponse } from '@eduhub/api-client';
import { authApi } from '../api/clients';
import { tokenStore, UNAUTHORIZED_EVENT } from '../api/http';

interface AuthValue {
  /** 로그인한 사용자. 없으면 null */
  user: UserResponse | null;
  isAdmin: boolean;
  /** 토큰이 만료·무효라서 로그인 화면으로 왔는지. 로그인 화면이 안내 문구를 보여 준다 */
  expired: boolean;
  /** 성공하면 사용자, 실패하면 예외(401 등)를 그대로 던진다 */
  login: (employeeNo: string, password: string) => Promise<UserResponse>;
  logout: () => void;
}

const AuthContext = createContext<AuthValue | null>(null);

/** 로그인 화면이 "원래 가려던 곳"을 읽는 location.state 모양 */
export interface LoginState {
  from?: Location;
}

/**
 * 로그인 상태 (NFR-03, D-15). BrowserRouter 안에 둔다.
 *
 * - 처음에는 tokenStore에 저장된 사용자를 쓰고, 토큰이 있으면 /api/me로 다시 확인한다 (새로고침)
 * - http 인터셉터가 401을 받으면 보내는 eduhub:unauthorized 신호를 듣고 로그인 화면으로 보낸다.
 *   이미 로그인 화면이면 다시 보내지 않는다 (401이 여러 번 와도 원래 가려던 곳을 /login으로 덮지 않게)
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserResponse | null>(() => (tokenStore.get() ? tokenStore.user() : null));
  const [expired, setExpired] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();
  const locationRef = useRef(location);
  locationRef.current = location;

  useEffect(() => {
    const onUnauthorized = () => {
      setUser(null);
      setExpired(true);
      const current = locationRef.current;
      if (current.pathname !== '/login') {
        navigate('/login', { state: { from: current } satisfies LoginState });
      }
    };
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
  }, [navigate]);

  // 새로고침: 저장된 토큰이 아직 유효한지 확인하고 최신 사용자 정보로 바꾼다. 401이면 위 신호가 처리한다
  useEffect(() => {
    if (!tokenStore.get()) return;
    authApi
      .getMe()
      .then((response) => {
        tokenStore.saveUser(response.data);
        setUser(response.data);
      })
      .catch(() => {});
  }, []);

  const login = useCallback(async (employeeNo: string, password: string) => {
    const { data } = await authApi.login({ employeeNo, password });
    if (!data.accessToken || !data.user) throw new Error('로그인 응답이 올바르지 않습니다');
    tokenStore.save(data.accessToken, data.user);
    setUser(data.user);
    setExpired(false);
    return data.user;
  }, []);

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
    setExpired(false);
  }, []);

  const value = useMemo(
    () => ({ user, isAdmin: user?.role === 'ADMIN', expired, login, logout }),
    [user, expired, login, logout],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error('useAuth는 AuthProvider 안에서만 쓸 수 있습니다');
  return value;
}
