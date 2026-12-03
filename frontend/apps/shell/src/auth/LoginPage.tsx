import { useState, type FormEvent } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { Alert, Box, Button, Paper, Stack, TextField, Typography } from '@mui/material';
import { problemOf } from '@eduhub/api-client';
import { useAuth, type LoginState } from './AuthContext';

/** 개발용 로그인 화면 (NFR-03, D-15). 로그인하면 원래 가려던 화면으로 돌아간다. */
export function LoginPage() {
  const { login, expired } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as LoginState | null)?.from;
  const [employeeNo, setEmployeeNo] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string>();

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(undefined);
    try {
      await login(employeeNo.trim(), password);
      const target = from && from.pathname !== '/login' ? `${from.pathname}${from.search ?? ''}` : '/courses';
      navigate(target, { replace: true });
    } catch (err) {
      const { status } = problemOf(err);
      setError(
        status === 401 || status === 400
          ? '사번 또는 비밀번호가 올바르지 않습니다.'
          : '로그인하지 못했습니다. 잠시 후 다시 시도해 주세요.',
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Box sx={{ display: 'grid', placeItems: 'center', py: { xs: 2, md: 6 } }}>
      <Paper component="form" onSubmit={onSubmit} aria-label="로그인" sx={{ p: { xs: 3, md: 5 }, borderRadius: 5, width: '100%', maxWidth: 420 }}>
        <Typography variant="h4" component="h1" sx={{ mb: 1 }}>
          로그인
        </Typography>
        <Typography color="text.secondary" sx={{ mb: 3 }}>
          사번과 비밀번호를 입력하세요.
        </Typography>
        <Stack spacing={2}>
          {expired && !error && <Alert severity="info">로그인이 만료되었습니다. 다시 로그인해 주세요.</Alert>}
          {error && <Alert severity="error">{error}</Alert>}
          <TextField
            label="사번"
            value={employeeNo}
            onChange={(e) => setEmployeeNo(e.target.value)}
            autoComplete="username"
            autoFocus
            required
          />
          <TextField
            label="비밀번호"
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete="current-password"
            required
          />
          <Button type="submit" variant="contained" size="large" disabled={submitting}>
            {submitting ? '로그인 중…' : '로그인'}
          </Button>
        </Stack>
      </Paper>
    </Box>
  );
}
