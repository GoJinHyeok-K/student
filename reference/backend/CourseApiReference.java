// 참조 코드 (빌드에 포함되지 않음). 과정 상세 조회 API를 사내 규칙(corp-common)대로 만든 모범 예 (D-22).
// 실제 CourseController는 아직 DTO를 그대로 반환한다 (프론트 계약 때문에 전환 보류, CorpRulesTest의 동결 목록).
package com.example.eduhub.course.controller;

import com.example.corp.common.api.ApiResponse;
import com.example.corp.common.error.BizException;
import com.example.corp.common.error.ErrorCode;
import com.example.eduhub.course.dto.CourseDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ① 도메인 에러 코드: 이름은 도메인_의미, HTTP 상태와 메시지를 함께 둔다 */
enum CourseErrorCode implements ErrorCode {
  COURSE_NOT_FOUND(HttpStatus.NOT_FOUND, "교육과정을 찾을 수 없습니다."),
  COURSE_CLOSED(HttpStatus.CONFLICT, "종료된 교육과정입니다.");

  private final HttpStatus status;
  private final String message;

  CourseErrorCode(HttpStatus status, String message) {
    this.status = status;
    this.message = message;
  }

  @Override
  public HttpStatus status() {
    return status;
  }

  @Override
  public String message() {
    return message;
  }
}

/** ② 서비스: 없으면 BizException. RuntimeException이나 문자열 예외를 새로 만들지 않는다 */
// public CourseDetailResponse getDetail(Long id) {
//   Course course = courseRepository.findWithSessionsById(id)
//       .orElseThrow(() -> new BizException(CourseErrorCode.COURSE_NOT_FOUND));
//   return CourseDetailResponse.from(course, ...);
// }

/** ③ 컨트롤러: 반환은 ApiResponse.ok(...). 오류 응답은 corp-common의 CorpExceptionHandler가 만든다 */
@Tag(name = "교육과정", description = "교육과정 조회")
@RestController
@RequestMapping("/api/v1/courses")
class CourseApiReference {

  private final CourseQueryServiceLike courseQueryService;

  CourseApiReference(CourseQueryServiceLike courseQueryService) {
    this.courseQueryService = courseQueryService;
  }

  @Operation(operationId = "getCourseDetail", summary = "과정 상세와 회차 조회")
  @GetMapping("/{id}")
  public ApiResponse<CourseDetailResponse> getDetail(@PathVariable Long id) {
    return ApiResponse.ok(courseQueryService.getDetail(id));
  }

  /** 참조용 자리 표시. 실제로는 course.service.CourseQueryService */
  interface CourseQueryServiceLike {
    CourseDetailResponse getDetail(Long id) throws BizException;
  }
}
