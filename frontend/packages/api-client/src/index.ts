import {
  AuthApi,
  Configuration,
  CourseAdminApi,
  CourseApi,
  EnrollmentAdminApi,
  EnrollmentApi,
  MyEnrollmentApi,
} from './generated';
import { http } from './auth';

/**
 * @eduhub/api-client 진입점 (6주차, MFE 분리).
 *
 * - generated/: 백엔드 OpenAPI 스펙(/api-docs)에서 생성한 코드. 직접 고치지 않는다 (npm run generate:api로 다시 만든다)
 * - auth.ts: 손으로 쓴 토큰 보관·첨부, 401 처리
 * - 이 파일: 생성된 *Api 클래스의 인스턴스를 한 곳에서 만든다. shell과 remote는 이 인스턴스만 쓴다
 */
export * from './generated';
export { http, problemOf, tokenStore, UNAUTHORIZED_EVENT } from './auth';

// basePath '': 같은 origin의 /api → 개발 서버 프록시(또는 배포 서버)가 백엔드로 넘긴다 (D-08)
const configuration = new Configuration({ basePath: '' });

/** 로그인과 현재 사용자 (NFR-03) */
export const authApi = new AuthApi(configuration, undefined, http);
/** 과정 목록·상세 (FR-01, FR-02) */
export const courseApi = new CourseApi(configuration, undefined, http);
/** 관리자용 과정·회차 등록, 수정, 종료 (FR-03) */
export const courseAdminApi = new CourseAdminApi(configuration, undefined, http);
/** 수강 신청·취소 (FR-04~06) */
export const enrollmentApi = new EnrollmentApi(configuration, undefined, http);
/** 내 신청 내역 (FR-07) */
export const myEnrollmentApi = new MyEnrollmentApi(configuration, undefined, http);
/** 회차 명단과 수료 처리, 관리자 (FR-08) */
export const enrollmentAdminApi = new EnrollmentAdminApi(configuration, undefined, http);
