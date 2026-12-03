// remote 모듈의 타입 선언 (federation의 dts: false이므로 직접 쓴다). remote의 export 모양이 바뀌면 여기도 고친다
declare module 'courseMfe/CourseListPage' {
  import type { ComponentType } from 'react';
  export const CourseListPage: ComponentType<{ onSelect?: (courseId: number) => void; variant?: 'cards' | 'table' }>;
}
declare module 'courseMfe/CourseDetailPage' {
  import type { ComponentType, ReactNode } from 'react';
  import type { CourseDetailResponse, SessionResponse } from '@eduhub/api-client';
  export type SessionAction = (session: SessionResponse, course: CourseDetailResponse, reload: () => void) => ReactNode;
  export const CourseDetailPage: ComponentType<{ courseId: number; onBack: () => void; sessionAction?: SessionAction }>;
}
declare module 'courseMfe/AdminCoursePage' {
  import type { ComponentType } from 'react';
  export const AdminCoursePage: ComponentType;
}
declare module 'enrollmentMfe/EnrollButton' {
  import type { ComponentType } from 'react';
  export const EnrollButton: ComponentType<{ sessionId: number; onEnrolled?: () => void }>;
}
declare module 'enrollmentMfe/MyEnrollmentsPage' {
  import type { ComponentType } from 'react';
  export const MyEnrollmentsPage: ComponentType;
}
declare module 'enrollmentMfe/RosterPage' {
  import type { ComponentType } from 'react';
  export const RosterPage: ComponentType<{ sessionId: number }>;
}
