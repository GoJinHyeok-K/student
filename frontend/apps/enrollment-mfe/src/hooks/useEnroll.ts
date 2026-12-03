import { useCallback, useState } from 'react';
import type { EnrollmentResponse } from '@eduhub/api-client';
import { enrollmentApi } from '../api/clients';
import { problemOf } from '../api/http';

/** 409 code별 안내 문구 (D-13) */
const CONFLICT_MESSAGES: Record<string, string> = {
  ALREADY_ENROLLED: '이미 신청한 회차입니다.',
  SESSION_FULL: '정원과 대기 인원이 모두 찼습니다.',
  ENROLLMENT_CLOSED: '신청 기간이 지났습니다.',
  SESSION_CLOSED: '종료된 회차입니다.',
};

export function enrollErrorMessage(e: unknown): string {
  const { status, code, detail } = problemOf(e);
  if (status === 409) return (code && CONFLICT_MESSAGES[code]) ?? detail ?? '신청할 수 없는 회차입니다.';
  if (status === 404) return '회차를 찾을 수 없습니다.';
  if (status === 503) return '신청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.';
  return '신청하지 못했습니다. 잠시 후 다시 시도해 주세요.';
}

/** 수강 신청 (FR-04). 신청자는 서버가 토큰에서 정한다. 성공하면 응답, 실패하면 undefined와 error 문구 */
export function useEnroll() {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string>();

  const enroll = useCallback(async (sessionId: number): Promise<EnrollmentResponse | undefined> => {
    setSubmitting(true);
    setError(undefined);
    try {
      return (await enrollmentApi.enroll(sessionId)).data;
    } catch (e) {
      // 401은 http 인터셉터가 로그인 화면으로 보낸다
      setError(enrollErrorMessage(e));
      return undefined;
    } finally {
      setSubmitting(false);
    }
  }, []);

  return { enroll, submitting, error };
}
