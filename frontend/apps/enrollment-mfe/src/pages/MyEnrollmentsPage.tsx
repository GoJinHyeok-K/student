import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Chip,
  Link,
  Paper,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  ToggleButton,
  ToggleButtonGroup,
  Typography,
} from '@mui/material';
import type { GetMyEnrollmentsStatusEnum, MyEnrollmentResponse } from '@eduhub/api-client';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { EmptyState } from '../components/ui';
import { formatDate } from '../courseLabels';
import { useCancelEnrollment } from '../hooks/useCancelEnrollment';
import { useMyEnrollments } from '../hooks/useMyEnrollments';
import { ENROLLMENT_STATUS, enrollmentStatusLabel } from '../enrollmentLabels';

type Filter = 'ALL' | GetMyEnrollmentsStatusEnum;

const FILTERS: { value: Filter; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'CONFIRMED', label: '확정' },
  { value: 'WAITING', label: '대기' },
  { value: 'CANCELLED', label: '취소' },
  { value: 'COMPLETED', label: '수료' },
];

/**
 * 내 신청 내역 (FR-07)과 취소 (FR-06). 상태 필터와 최근 신청순 목록. 6주차에 enrollment-mfe로 옮긴다.
 * 확정·대기 줄은 확인 후 취소하고 목록을 다시 불러온다. 확정을 취소하면 서버가 대기 1순위를 확정한다.
 */
export function MyEnrollmentsPage() {
  const [filter, setFilter] = useState<Filter>('ALL');
  const { data, loading, error, reload } = useMyEnrollments(filter === 'ALL' ? undefined : filter);
  const { cancel, cancelling, error: cancelError, clearError } = useCancelEnrollment();
  const [target, setTarget] = useState<MyEnrollmentResponse>();
  const [notice, setNotice] = useState<string>();

  const onConfirmCancel = async () => {
    if (target?.enrollmentId === undefined) return;
    if (await cancel(target.enrollmentId)) {
      setNotice(`${target.courseTitle} 신청을 취소했습니다.`);
      setTarget(undefined);
      reload();
    }
  };

  return (
    <>
      <Typography variant="overline" color="primary">
        My Learning
      </Typography>
      <Typography variant="h4" component="h1" sx={{ mb: 3 }}>
        내 신청 내역
      </Typography>

      <ToggleButtonGroup
        value={filter}
        exclusive
        size="small"
        aria-label="상태 필터"
        onChange={(_, v: Filter | null) => v && setFilter(v)}
        sx={{ mb: 2.5, flexWrap: 'wrap' }}
      >
        {FILTERS.map((f) => (
          <ToggleButton key={f.value} value={f.value} sx={{ px: 2 }}>
            {f.label}
          </ToggleButton>
        ))}
      </ToggleButtonGroup>

      {notice && (
        <Alert severity="success" sx={{ mb: 2, borderRadius: 3 }} onClose={() => setNotice(undefined)}>
          {notice}
        </Alert>
      )}

      {error ? (
        <Alert severity="error" sx={{ borderRadius: 3 }}>
          신청 내역을 불러오지 못했습니다.
        </Alert>
      ) : loading && !data ? (
        <Skeleton variant="rounded" height={200} sx={{ borderRadius: 4 }} animation="wave" />
      ) : !data || data.length === 0 ? (
        <Paper sx={{ borderRadius: 4 }}>
          <EmptyState
            title="신청 내역이 없습니다"
            description="교육과정에서 회차를 골라 신청해 보세요."
            action={
              <Link component={RouterLink} to="/courses">
                교육과정 보러 가기
              </Link>
            }
          />
        </Paper>
      ) : (
        <TableContainer component={Paper} sx={{ borderRadius: 4 }}>
          <Table aria-label="내 신청 내역">
            <TableHead>
              <TableRow>
                <TableCell>과정</TableCell>
                <TableCell>시작일</TableCell>
                <TableCell>장소</TableCell>
                <TableCell>상태</TableCell>
                <TableCell>신청일</TableCell>
                <TableCell align="right" />
              </TableRow>
            </TableHead>
            <TableBody>
              {data.map((e) => (
                <TableRow key={e.enrollmentId} hover>
                  <TableCell>
                    <Link component={RouterLink} to={`/courses/${e.courseId}`} fontWeight={600} underline="hover">
                      {e.courseTitle}
                    </Link>
                  </TableCell>
                  <TableCell>{formatDate(e.startDate)}</TableCell>
                  <TableCell>{e.place}</TableCell>
                  <TableCell>
                    <Chip
                      size="small"
                      label={enrollmentStatusLabel(e.status, e.waitingNo)}
                      color={ENROLLMENT_STATUS[e.status ?? '']?.color ?? 'default'}
                    />
                  </TableCell>
                  <TableCell>
                    <Box component="span" sx={{ color: 'text.secondary' }}>
                      {e.enrolledAt ? formatDate(e.enrolledAt.slice(0, 10)) : '-'}
                    </Box>
                  </TableCell>
                  <TableCell align="right">
                    {(e.status === 'CONFIRMED' || e.status === 'WAITING') && (
                      <Button
                        size="small"
                        color="error"
                        aria-label={`${e.courseTitle} 신청 취소`}
                        onClick={() => {
                          clearError();
                          setNotice(undefined);
                          setTarget(e);
                        }}
                      >
                        취소
                      </Button>
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      <ConfirmDialog
        open={target !== undefined}
        title="신청을 취소할까요?"
        message={`${target?.courseTitle ?? ''} (${formatDate(target?.startDate)}) 신청을 취소합니다. 확정 자리는 대기 1순위에게 넘어가며 되돌릴 수 없습니다.`}
        confirmLabel="신청 취소"
        closeLabel="닫기"
        saving={cancelling}
        error={cancelError}
        onConfirm={onConfirmCancel}
        onClose={() => setTarget(undefined)}
      />
    </>
  );
}
