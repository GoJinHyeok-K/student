/**
 * 알림 도메인. 신청 확정·대기 승급 알림을 DB와 로그에 남긴다 (FR-09, D-19).
 *
 * <p>의존 규칙: enrollment의 이벤트(EnrollmentConfirmedEvent)만 받는다. course·enrollment·common은 notification을
 * 참조하지 않는다(이벤트로만 연결).
 *
 * <p>내부 구조: service(이벤트 리스너), repository, domain(엔티티)
 */
package com.example.eduhub.notification;
