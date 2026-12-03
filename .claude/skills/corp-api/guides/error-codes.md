# 에러 코드 추가 방법

1. 도메인 패키지에 enum을 만든다: `<도메인>/domain/<Domain>ErrorCode implements com.example.corp.common.error.ErrorCode`
2. 이름 규칙: `도메인_의미` 대문자 (예: `COURSE_NOT_FOUND`, `ENROLLMENT_SESSION_FULL`, `ENROLLMENT_CANCEL_DEADLINE_PASSED`)
3. 각 상수는 `HttpStatus`와 사용자에게 보일 한국어 메시지를 가진다. `ErrorCode`가 요구하는 메서드는 `name()`, `status()`, `message()` 세 개
4. 던질 때: `throw new BizException(CourseErrorCode.COURSE_NOT_FOUND);` → `CorpExceptionHandler`가 `ApiResponse.fail(code)`와 `status()`로 응답

## HTTP 상태 고르기
| 상황 | 상태 |
|---|---|
| 대상이 없다 (또는 남의 것이라 존재를 숨긴다) | 404 NOT_FOUND |
| 지금 상태에서 할 수 없다 (정원 초과, 이미 신청, 마감 지남) | 409 CONFLICT |
| 입력 형식 오류 | 400 — 직접 만들지 말고 Bean Validation (`COMMON_INVALID_INPUT`이 자동) |
| 로그인·권한 | `CommonErrorCode.COMMON_UNAUTHORIZED` / `COMMON_FORBIDDEN` (보안 설정이 먼저 막는다) |

## 하지 않는 것
- `new RuntimeException("...")`, 문자열 메시지만 있는 예외 클래스 새로 만들기 (`CorpRulesTest`가 잡는다)
- 같은 의미의 코드를 도메인마다 중복 정의하기 (공통이면 `CommonErrorCode`를 쓴다)
