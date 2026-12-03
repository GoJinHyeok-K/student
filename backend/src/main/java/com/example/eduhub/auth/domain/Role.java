package com.example.eduhub.auth.domain;

/** 사용자 역할 (D-15). 토큰의 role 클레임 값이며, Spring Security 권한으로는 ROLE_ 접두어를 붙인다. */
public enum Role {
  EMPLOYEE,
  ADMIN
}
