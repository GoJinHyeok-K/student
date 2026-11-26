import { useCallback, useState } from 'react';
import { enrollmentApi } from '../api/clients';
import { problemOf } from '../api/http';

export function cancelErrorMessage(e: unknown): string {
  const { status, code, detail } = problemOf(e);
  if (status === 409 && code === 'CANCEL_CLOSED') return detail ?? '회차 시작일 전날까지만 취소할 수 있습니다.';
  if (status === 409) return '이미 취소했거나 수료한 신청입니다.';
  if (status === 404) return '신청을 찾을 수 없습니다.';
  return '취소하지 못했습니다. 잠시 후 다시 시도해 주세요.';
}

/** 내 신청 취소 (FR-06). 확정을 취소하면 서버가 대기 1순위를 확정한다. 성공하면 true */
export function useCancelEnrollment() {
  const [cancelling, setCancelling] = useState(false);
  const [error, setError] = useState<string>();

  const cancel = useCallback(async (enrollmentId: number): Promise<boolean> => {
    setCancelling(true);
    setError(undefined);
    try {
      await enrollmentApi.cancelEnrollment(enrollmentId);
      return true;
    } catch (e) {
      setError(cancelErrorMessage(e));
      return false;
    } finally {
      setCancelling(false);
    }
  }, []);

  return { cancel, cancelling, error, clearError: useCallback(() => setError(undefined), []) };
}
