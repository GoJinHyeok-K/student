import { useCallback, useEffect, useState } from 'react';
import type { CompletionResult, RosterResponse } from '@eduhub/api-client';
import { enrollmentAdminApi } from '../api/clients';
import { problemOf } from '../api/http';

export function rosterErrorMessage(e: unknown): string {
  const { status, detail } = problemOf(e);
  if (status === 403) return '관리자만 볼 수 있습니다.';
  if (status === 404) return '회차를 찾을 수 없습니다.';
  if (status === 409) return detail ?? '지금은 수료 처리할 수 없습니다.';
  if (status === 400) return '수료 처리할 사원을 선택해 주세요.';
  return '요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.';
}

/**
 * 회차 명단과 수료 처리 (FR-08, 관리자). complete는 성공하면 결과를, 실패하면 undefined와 completeError 문구.
 * 수료 처리가 끝나면 명단을 다시 불러온다.
 */
export function useRoster(sessionId: number) {
  const [data, setData] = useState<RosterResponse>();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string>();
  const [version, setVersion] = useState(0);
  const [completing, setCompleting] = useState(false);
  const [completeError, setCompleteError] = useState<string>();

  useEffect(() => {
    let ignore = false;
    setError(undefined);
    enrollmentAdminApi
      .getRoster(sessionId)
      .then((response) => {
        if (!ignore) setData(response.data);
      })
      .catch((e: unknown) => {
        if (!ignore) setError(rosterErrorMessage(e));
      })
      .finally(() => {
        if (!ignore) setLoading(false);
      });
    return () => {
      ignore = true;
    };
  }, [sessionId, version]);

  const complete = useCallback(
    async (employeeIds: number[]): Promise<CompletionResult | undefined> => {
      setCompleting(true);
      setCompleteError(undefined);
      try {
        const result = (await enrollmentAdminApi.completeEnrollments(sessionId, { employeeIds })).data;
        setVersion((v) => v + 1);
        return result;
      } catch (e) {
        setCompleteError(rosterErrorMessage(e));
        return undefined;
      } finally {
        setCompleting(false);
      }
    },
    [sessionId],
  );

  return { data, loading, error, complete, completing, completeError };
}
