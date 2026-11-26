import { useCallback, useEffect, useState } from 'react';
import type { GetMyEnrollmentsStatusEnum, MyEnrollmentResponse } from '@eduhub/api-client';
import { myEnrollmentApi } from '../api/clients';

/** 내 신청 내역 (FR-07). status가 없으면 전체. 서버가 최근 신청순으로 준다 */
export function useMyEnrollments(status?: GetMyEnrollmentsStatusEnum) {
  const [data, setData] = useState<MyEnrollmentResponse[]>();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>();
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let ignore = false;
    setLoading(true);
    setError(undefined);
    myEnrollmentApi
      .getMyEnrollments(status)
      .then((response) => {
        if (!ignore) setData(response.data);
      })
      .catch((e: unknown) => {
        if (!ignore) setError(e);
      })
      .finally(() => {
        if (!ignore) setLoading(false);
      });
    return () => {
      ignore = true;
    };
  }, [status, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { data, loading, error, reload };
}
