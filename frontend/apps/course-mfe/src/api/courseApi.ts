import { CourseAdminApi, CourseApi } from '@eduhub/api-client';
import { configuration } from './configuration';
import { http } from './http';

// 생성된 클라이언트의 인스턴스는 src/api 안에서만 만든다. 모두 토큰을 붙이는 http 인스턴스를 쓴다 (NFR-03)
export const courseApi = new CourseApi(configuration, undefined, http);

/** 관리자용 과정·회차 등록, 수정, 종료 (FR-03) */
export const courseAdminApi = new CourseAdminApi(configuration, undefined, http);
