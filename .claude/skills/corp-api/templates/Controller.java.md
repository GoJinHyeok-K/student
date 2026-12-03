# Controller 템플릿 (corp-common)

```java
package com.example.eduhub.<도메인>.controller;

import com.example.corp.common.api.ApiResponse;
import com.example.corp.common.auth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@Tag(name = "<도메인>", description = "<설명>")
@RestController
@RequestMapping("/api/v1/<자원>")
public class XxxController {

  private final XxxQueryService xxxQueryService;
  private final XxxCommandService xxxCommandService;

  public XxxController(XxxQueryService xxxQueryService, XxxCommandService xxxCommandService) {
    this.xxxQueryService = xxxQueryService;
    this.xxxCommandService = xxxCommandService;
  }

  @Operation(operationId = "getXxx", summary = "<한 줄 설명>")
  @GetMapping("/{id}")
  public ApiResponse<XxxResponse> get(@PathVariable Long id) {
    return ApiResponse.ok(xxxQueryService.get(id)); // 없으면 서비스가 BizException(XxxErrorCode.XXX_NOT_FOUND)
  }

  @Operation(operationId = "createXxx", summary = "<한 줄 설명>")
  @PostMapping
  public ApiResponse<XxxResponse> create(
      @Valid @RequestBody XxxCreateRequest request,
      @Parameter(hidden = true) CurrentUser user) { // 사용자는 토큰에서만. 본문의 userId를 믿지 않는다
    return ApiResponse.ok(xxxCommandService.create(request, user.employeeId()));
  }
}
```

- 반환 타입은 항상 `ApiResponse<T>` (값이 없으면 `ApiResponse<Void>`와 `ApiResponse.ok()`)
- `CurrentUser` 파라미터에는 `@Parameter(hidden = true)`를 붙여 OpenAPI 문서에 나오지 않게 한다
- 업무 오류는 서비스·엔티티에서 `BizException`으로 던진다. 컨트롤러에서 try/catch로 바꾸지 않는다
