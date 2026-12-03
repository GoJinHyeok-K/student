package com.example.corp.common.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.corp.common.api.ApiResponse;
import com.example.corp.common.error.BizException;
import com.example.corp.common.error.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;

class CorpExceptionHandlerTest {

    enum SampleErrorCode implements ErrorCode {
        SAMPLE_NOT_FOUND(HttpStatus.NOT_FOUND, "샘플을 찾을 수 없습니다.");
        private final HttpStatus status; private final String message;
        SampleErrorCode(HttpStatus s, String m) { status = s; message = m; }
        public HttpStatus status() { return status; }
        public String message() { return message; }
    }

    record NameRequest(@NotBlank String name) {}

    @RestController
    static class SampleController {
        @GetMapping("/ok") ApiResponse<String> ok() { return ApiResponse.ok("hello"); }
        @GetMapping("/missing") ApiResponse<String> missing() { throw new BizException(SampleErrorCode.SAMPLE_NOT_FOUND); }
        @PostMapping("/names") ApiResponse<String> create(@Valid @RequestBody NameRequest req) { return ApiResponse.ok(req.name()); }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SampleController())
            .setControllerAdvice(new CorpExceptionHandler()).build();

    @Test
    void 성공은_success_true와_data() throws Exception {
        mvc.perform(get("/ok"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("hello"))
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    @Test
    void BizException은_ErrorCode의_상태와_코드로() throws Exception {
        mvc.perform(get("/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("SAMPLE_NOT_FOUND"))
                .andExpect(jsonPath("$.error.message").value("샘플을 찾을 수 없습니다."));
    }

    @Test
    void 입력값_검증_실패는_COMMON_INVALID_INPUT() throws Exception {
        mvc.perform(post("/names").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_INVALID_INPUT"))
                .andExpect(jsonPath("$.error.message").value(org.hamcrest.Matchers.startsWith("name:")));
    }
}
