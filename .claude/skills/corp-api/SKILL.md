---
name: corp-api
description: EduHub 백엔드에서 Controller, Service, 예외, 에러 코드를 새로 만들거나 수정할 때 사용한다. 사내 공통 모듈 corp-common의 ApiResponse, BizException, ErrorCode, CurrentUser 사용법과 템플릿을 제공한다.
---

# corp-api 사용 가이드
- 새 API 컨트롤러 → `templates/Controller.java.md`를 복사해서 시작
- 업무 오류·에러 코드 추가 → `guides/error-codes.md`
- 모범 구현 → `reference/backend/CourseApiReference.java`
- API가 실제로 있는지는 `libs/corp-common/src/main/java/com/example/corp/common/`에서 확인한다. 없는 메서드를 추측하지 않는다
- 기존 API(프레임에 기록된 위반)는 아직 DTO·ProblemDetail을 쓴다. 전환은 별도 작업이다 (D-22). 새 API만 이 규칙으로 만든다
