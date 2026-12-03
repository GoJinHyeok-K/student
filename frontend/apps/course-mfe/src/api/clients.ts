import { AuthApi, EnrollmentAdminApi, EnrollmentApi, MyEnrollmentApi } from '@eduhub/api-client';
import { configuration } from './configuration';
import { http } from './http';

/** 로그인과 현재 사용자 (NFR-03) */
export const authApi = new AuthApi(configuration, undefined, http);

/** 수강 신청 (FR-04) */
export const enrollmentApi = new EnrollmentApi(configuration, undefined, http);

/** 내 신청 내역 (FR-07) */
export const myEnrollmentApi = new MyEnrollmentApi(configuration, undefined, http);

/** 회차 명단과 수료 처리, 관리자 (FR-08) */
export const enrollmentAdminApi = new EnrollmentAdminApi(configuration, undefined, http);
