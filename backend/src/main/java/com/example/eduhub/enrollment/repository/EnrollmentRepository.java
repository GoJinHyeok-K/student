package com.example.eduhub.enrollment.repository;

import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.dto.MyEnrollmentResponse;
import com.example.eduhub.enrollment.dto.RosterEntry;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

  /** 같은 회차에 해당 상태의 신청이 있는지 (FR-04 중복 검사) */
  boolean existsBySessionIdAndEmployeeIdAndStatusIn(
      Long sessionId, Long employeeId, Collection<EnrollmentStatus> statuses);

  /** FR-05: 회차의 해당 상태 신청 수 (대기 상한·대기 순번). 회차 락 안에서 센다 */
  long countBySessionIdAndStatus(Long sessionId, EnrollmentStatus status);

  /** FR-06: 대기 1순위 (먼저 신청한 순, 같은 시각이면 id 순) */
  Optional<Enrollment> findFirstBySessionIdAndStatusOrderByEnrolledAtAscIdAsc(
      Long sessionId, EnrollmentStatus status);

  /** FR-06: 본인 신청의 회차 id. 남의 신청이면 비어 있다 (404로 존재를 숨긴다) */
  @Query("select e.session.id from Enrollment e where e.id = :id and e.employeeId = :employeeId")
  Optional<Long> findSessionIdOfOwnEnrollment(
      @Param("id") Long id, @Param("employeeId") Long employeeId);

  /**
   * FR-07: 내 신청 내역. 과정·회차·대기 순번까지 쿼리 한 번으로 가져온다 (NFR-02, N+1 없음).
   *
   * <p>대기 순번 = 같은 회차에서 나보다 먼저(같은 시각이면 id가 작거나 같은) 신청한 대기자 수. status가 null이면 전체.
   */
  @Query(
      """
      select new com.example.eduhub.enrollment.dto.MyEnrollmentResponse(
          e.id, s.id, c.id, c.title, s.startDate, s.place, e.status,
          (select count(w) from Enrollment w
            where w.session = s
              and w.status = com.example.eduhub.enrollment.domain.EnrollmentStatus.WAITING
              and (w.enrolledAt < e.enrolledAt or (w.enrolledAt = e.enrolledAt and w.id <= e.id))),
          e.enrolledAt)
      from Enrollment e join e.session s join s.course c
      where e.employeeId = :employeeId
        and (:status is null or e.status = :status)
      order by e.enrolledAt desc, e.id desc
      """)
  List<MyEnrollmentResponse> findMyEnrollments(
      @Param("employeeId") Long employeeId, @Param("status") EnrollmentStatus status);

  /**
   * FR-08: 회차 명단을 사번·이름과 함께. Enrollment는 사원을 id로만 가지므로 Employee와 ON으로 조인한다. 신청순(대기자는 이 순서가 대기 순번).
   */
  @Query(
      """
      select new com.example.eduhub.enrollment.dto.RosterEntry(
          e.id, m.id, m.employeeNo, m.name, m.department, e.status)
      from Enrollment e join Employee m on m.id = e.employeeId
      where e.session.id = :sessionId and e.status in :statuses
      order by e.enrolledAt, e.id
      """)
  List<RosterEntry> findRoster(
      @Param("sessionId") Long sessionId, @Param("statuses") Collection<EnrollmentStatus> statuses);

  /** FR-08: 수료 처리 대상 신청 (취소 이력까지 모두) */
  List<Enrollment> findBySessionIdAndEmployeeIdIn(Long sessionId, Collection<Long> employeeIds);
}
