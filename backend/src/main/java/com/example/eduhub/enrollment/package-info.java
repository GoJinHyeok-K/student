/**
 * 수강 신청 도메인. 신청, 대기, 취소, 수료를 담당한다 (FR-04~08, D-01~03). 확정되면 {@link
 * com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent}를 발행하고 알림 기록은 notification 패키지가 한다
 * (FR-09).
 *
 * <p>의존 규칙: course 도메인을 참조할 수 있다. 반대 방향은 금지한다. notification은 참조하지 않는다(이벤트로만 연결).
 *
 * <p>내부 구조: controller, service, repository, domain(엔티티), dto
 */
package com.example.eduhub.enrollment;
