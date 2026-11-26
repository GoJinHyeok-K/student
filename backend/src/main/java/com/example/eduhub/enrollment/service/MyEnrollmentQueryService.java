package com.example.eduhub.enrollment.service;

import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.dto.MyEnrollmentResponse;
import com.example.eduhub.enrollment.repository.EnrollmentRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 신청 내역 조회 (FR-07). 한 사원의 신청은 많아야 수십 건이라 페이지 없이 전체를 돌려준다. */
@Service
@Transactional(readOnly = true)
public class MyEnrollmentQueryService {

  private final EnrollmentRepository enrollmentRepository;

  public MyEnrollmentQueryService(EnrollmentRepository enrollmentRepository) {
    this.enrollmentRepository = enrollmentRepository;
  }

  /** status가 null이면 전체. 최근 신청순 */
  public List<MyEnrollmentResponse> findMine(Long employeeId, EnrollmentStatus status) {
    return enrollmentRepository.findMyEnrollments(employeeId, status);
  }
}
