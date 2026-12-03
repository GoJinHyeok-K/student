import { useState } from 'react';
import { Link as RouterLink, useLocation } from 'react-router-dom';
import { Alert, Button, Stack } from '@mui/material';
import { useAuth, type LoginState } from '../auth/AuthContext';
import { useEnroll } from '../hooks/useEnroll';

interface EnrollButtonProps {
  sessionId: number;
  /** 신청에 성공하면 부른다 (상세 화면의 남은 자리 갱신) */
  onEnrolled?: () => void;
}

/**
 * 회차 신청 버튼 (FR-04). 로그인하지 않았으면 로그인 화면으로 안내한다.
 * 6주차에 enrollment-mfe로 옮긴다.
 */
export function EnrollButton({ sessionId, onEnrolled }: EnrollButtonProps) {
  const { user } = useAuth();
  const location = useLocation();
  const { enroll, submitting, error } = useEnroll();
  const [message, setMessage] = useState<string>();

  if (!user) {
    return (
      <Button
        component={RouterLink}
        to="/login"
        state={{ from: location } satisfies LoginState}
        variant="outlined"
        size="small"
      >
        로그인 후 신청
      </Button>
    );
  }

  const onClick = async () => {
    setMessage(undefined);
    const result = await enroll(sessionId);
    if (!result) return;
    setMessage(
      result.status !== 'WAITING'
        ? '신청이 확정되었습니다.'
        : result.waitingNo
          ? `대기 ${result.waitingNo}번으로 등록되었습니다.`
          : '대기자로 등록되었습니다.',
    );
    onEnrolled?.();
  };

  return (
    <Stack spacing={1} sx={{ alignItems: { sm: 'flex-end' }, minWidth: 160 }}>
      <Button variant="contained" size="small" onClick={onClick} disabled={submitting}>
        {submitting ? '신청 중…' : '신청'}
      </Button>
      {message && (
        <Alert severity="success" sx={{ py: 0 }}>
          {message}
        </Alert>
      )}
      {error && (
        <Alert severity="warning" sx={{ py: 0 }}>
          {error}
        </Alert>
      )}
    </Stack>
  );
}
