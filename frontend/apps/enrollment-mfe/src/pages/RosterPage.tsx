import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Chip,
  Link,
  Paper,
  Skeleton,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import type { CompletionResult, RosterEntry } from '@eduhub/api-client';
import { EmptyState, SectionHeader } from '../components/ui';
import { formatDate } from '../courseLabels';
import { useRoster } from '../hooks/useRoster';
import { ENROLLMENT_STATUS } from '../enrollmentLabels';

function personLabel(entries: RosterEntry[], employeeId?: number) {
  const e = entries.find((x) => x.employeeId === employeeId);
  return e ? `${e.name}(${e.employeeNo})` : `사원 ${employeeId}`;
}

/** 수료 처리 결과 안내 (D-16): 처리한 수와, 처리하지 않은 사원·사유 */
function ResultAlert({ result, entries }: { result: CompletionResult; entries: RosterEntry[] }) {
  const failed = result.failed ?? [];
  return (
    <Alert severity={failed.length ? 'warning' : 'success'} sx={{ mb: 2, borderRadius: 3 }}>
      {result.completed?.length ?? 0}명을 수료 처리했습니다.
      {failed.length > 0 && (
        <Box component="ul" sx={{ m: 0, mt: 0.5, pl: 2.5 }}>
          {failed.map((f) => (
            <li key={f.employeeId}>
              {personLabel(entries, f.employeeId)}: {f.reason}
            </li>
          ))}
        </Box>
      )}
    </Alert>
  );
}

/** 회차 명단과 수료 처리 (FR-08, 관리자). 6주차에 enrollment-mfe로 옮긴다. */
export function RosterPage({ sessionId }: { sessionId: number }) {
  const { data, loading, error, complete, completing, completeError } = useRoster(sessionId);
  const [selected, setSelected] = useState<number[]>([]);
  const [result, setResult] = useState<CompletionResult>();

  if (loading) return <Skeleton variant="rounded" height={320} sx={{ borderRadius: 4 }} animation="wave" />;
  if (error || !data) {
    return (
      <Alert severity="warning" sx={{ borderRadius: 3 }}>
        {error ?? '명단을 불러오지 못했습니다.'}
      </Alert>
    );
  }

  const confirmed = data.confirmed ?? [];
  const waiting = data.waiting ?? [];
  const toggle = (id: number) =>
    setSelected((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));

  const onComplete = async () => {
    setResult(undefined);
    const r = await complete(selected);
    if (r) {
      setResult(r);
      setSelected([]);
    }
  };

  return (
    <>
      <Link component={RouterLink} to={`/courses/${data.courseId}`} underline="hover" color="text.secondary">
        ← 과정 상세로
      </Link>
      <Typography variant="overline" color="primary" component="p" sx={{ mt: 2 }}>
        Roster
      </Typography>
      <Typography variant="h4" component="h1">
        {data.courseTitle} 명단
      </Typography>
      <Typography color="text.secondary" sx={{ mt: 0.5, mb: 3 }}>
        {formatDate(data.startDate)} · {data.place} · 정원 {data.capacity}명
      </Typography>

      {result && <ResultAlert result={result} entries={confirmed.concat(waiting)} />}
      {completeError && (
        <Alert severity="error" sx={{ mb: 2, borderRadius: 3 }}>
          {completeError}
        </Alert>
      )}

      <SectionHeader
        title="확정자"
        count={confirmed.length}
        action={
          <Button variant="contained" disabled={selected.length === 0 || completing} onClick={onComplete}>
            {completing ? '처리 중…' : `선택한 ${selected.length}명 수료 처리`}
          </Button>
        }
      />
      {confirmed.length === 0 ? (
        <Paper sx={{ borderRadius: 4, mb: 4 }}>
          <EmptyState title="확정된 신청자가 없습니다" />
        </Paper>
      ) : (
        <TableContainer component={Paper} sx={{ borderRadius: 4, mb: 4 }}>
          <Table aria-label="확정자">
            <TableHead>
              <TableRow>
                <TableCell padding="checkbox" />
                <TableCell>이름</TableCell>
                <TableCell>사번</TableCell>
                <TableCell>부서</TableCell>
                <TableCell>상태</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {confirmed.map((e) => {
                const done = e.status === 'COMPLETED';
                const id = e.employeeId!;
                return (
                  <TableRow key={e.enrollmentId} hover={!done}>
                    <TableCell padding="checkbox">
                      <Checkbox
                        checked={selected.includes(id)}
                        disabled={done}
                        onChange={() => toggle(id)}
                        inputProps={{ 'aria-label': `${e.name} 선택` }}
                      />
                    </TableCell>
                    <TableCell>{e.name}</TableCell>
                    <TableCell>{e.employeeNo}</TableCell>
                    <TableCell>{e.department ?? '-'}</TableCell>
                    <TableCell>
                      <Chip
                        size="small"
                        label={ENROLLMENT_STATUS[e.status ?? '']?.label ?? e.status}
                        color={ENROLLMENT_STATUS[e.status ?? '']?.color ?? 'default'}
                      />
                    </TableCell>
                  </TableRow>
                );
              })}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      <SectionHeader title="대기자" count={waiting.length} />
      {waiting.length === 0 ? (
        <Paper sx={{ borderRadius: 4 }}>
          <EmptyState title="대기자가 없습니다" />
        </Paper>
      ) : (
        <TableContainer component={Paper} sx={{ borderRadius: 4 }}>
          <Table aria-label="대기자">
            <TableHead>
              <TableRow>
                <TableCell>순번</TableCell>
                <TableCell>이름</TableCell>
                <TableCell>사번</TableCell>
                <TableCell>부서</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {waiting.map((e) => (
                <TableRow key={e.enrollmentId}>
                  <TableCell>
                    <Stack direction="row" spacing={0.5}>
                      <Chip size="small" color="warning" label={`대기 ${e.waitingNo}번`} />
                    </Stack>
                  </TableCell>
                  <TableCell>{e.name}</TableCell>
                  <TableCell>{e.employeeNo}</TableCell>
                  <TableCell>{e.department ?? '-'}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}
    </>
  );
}
