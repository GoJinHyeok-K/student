package com.example.eduhub.enrollment.dto;

import java.util.List;

/** 수료 처리 결과 (FR-08, D-16). 되는 사람만 처리하고, 안 된 사람은 사유와 함께 돌려준다. */
public record CompletionResult(List<Long> completed, List<Failure> failed) {

  public record Failure(Long employeeId, String reason) {}
}
