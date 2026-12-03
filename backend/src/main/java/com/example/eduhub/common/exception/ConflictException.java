package com.example.eduhub.common.exception;

/**
 * 현재 상태에서 할 수 없는 요청일 때 던진다 (예: 종료된 과정 수정). {@link GlobalExceptionHandler}가 409로 바꾼다.
 *
 * <p>클라이언트가 원인을 구분해야 하면 {@code code}를 함께 넘긴다. 없으면 null이다.
 */
public class ConflictException extends RuntimeException {

  private final String code;

  public ConflictException(String message) {
    this(null, message);
  }

  public ConflictException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String getCode() {
    return code;
  }
}
