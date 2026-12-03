package com.example.eduhub.auth.dto;

import com.example.eduhub.auth.domain.Employee;
import com.example.eduhub.auth.domain.Role;

/** 현재 사용자 정보 (로그인 응답의 user, GET /api/me). */
public record UserResponse(
    Long employeeId, String employeeNo, String name, String department, Role role) {

  public static UserResponse from(Employee employee) {
    return new UserResponse(
        employee.getId(),
        employee.getEmployeeNo(),
        employee.getName(),
        employee.getDepartment(),
        employee.getRole());
  }
}
