package com.example.eduhub.course.domain;

/** 회차 규칙 위반 409 응답의 code 값 (FR-04). */
public final class CourseSessionErrorCode {

  public static final String SESSION_FULL = "SESSION_FULL";
  public static final String SESSION_CLOSED = "SESSION_CLOSED";

  private CourseSessionErrorCode() {}
}
