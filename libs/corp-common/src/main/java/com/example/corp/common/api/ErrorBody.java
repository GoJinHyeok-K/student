package com.example.corp.common.api;

/** 실패 응답의 error 부분. code는 ErrorCode의 이름 (화면이 분기할 때 쓰는 값) */
public record ErrorBody(String code, String message) {}
