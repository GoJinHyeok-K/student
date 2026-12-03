package com.example.eduhub.auth.dto;

/** 로그인 결과. expiresIn은 초 단위이며, 리프레시 토큰은 없다 (만료되면 다시 로그인). */
public record LoginResponse(String accessToken, long expiresIn, UserResponse user) {}
