import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { Alert } from '@mui/material';
import { useAuth, type LoginState } from './AuthContext';

/**
 * 로그인이 필요한 화면을 감싼다. 로그인하지 않았으면 원래 경로를 state.from에 담아 /login으로 보낸다.
 * admin이면 관리자(ADMIN)만 볼 수 있다. 백엔드도 같은 규칙으로 403을 주므로 화면 검사는 안내용이다.
 */
export function RequireAuth({ admin = false, children }: { admin?: boolean; children: ReactNode }) {
  const { user, isAdmin } = useAuth();
  const location = useLocation();

  if (!user) {
    return <Navigate to="/login" replace state={{ from: location } satisfies LoginState} />;
  }
  if (admin && !isAdmin) {
    return (
      <Alert severity="warning" sx={{ borderRadius: 3 }}>
        관리자만 사용할 수 있는 화면입니다.
      </Alert>
    );
  }
  return <>{children}</>;
}
