package com.example.eduhub.common.web;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 첫 화면과 화면 주소(/courses/1 등)는 shell의 index.html로 보낸다. 새로고침·직접 접속 대비 (운영 웹 서버의 try_files 역할, D-20).
 * /api, /assets, /mfe는 해당하지 않는다. API가 아니므로 OpenAPI 문서에서는 숨긴다.
 */
@Controller
@ConditionalOnExpression("!'${eduhub.web-root:}'.isBlank()")
class SpaForwardController {

  @Operation(hidden = true)
  @GetMapping({"/", "/login", "/courses", "/courses/**", "/my/**", "/admin/**"})
  String shell() {
    return "forward:/index.html";
  }
}
