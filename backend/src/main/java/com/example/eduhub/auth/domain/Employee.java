package com.example.eduhub.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * 사원 계정 (NFR-03, D-15). 회원가입·비밀번호 변경은 범위 밖이라 setter가 없다.
 *
 * <p>passwordHash가 null이면 로그인할 수 없는 계정이다.
 */
@Entity
@Table(name = "employee")
public class Employee {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "employee_no", nullable = false, length = 20, unique = true)
  private String employeeNo;

  @Column(nullable = false, length = 50)
  private String name;

  @Column(length = 50)
  private String department;

  @Column(name = "password_hash", length = 100)
  private String passwordHash;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Role role;

  protected Employee() {}

  public Employee(
      String employeeNo, String name, String department, String passwordHash, Role role) {
    this.employeeNo = Objects.requireNonNull(employeeNo, "employeeNo");
    this.name = Objects.requireNonNull(name, "name");
    this.department = department;
    this.passwordHash = passwordHash;
    this.role = Objects.requireNonNull(role, "role");
  }

  public Long getId() {
    return id;
  }

  public String getEmployeeNo() {
    return employeeNo;
  }

  public String getName() {
    return name;
  }

  public String getDepartment() {
    return department;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public Role getRole() {
    return role;
  }
}
