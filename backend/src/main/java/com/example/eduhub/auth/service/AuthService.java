package com.example.eduhub.auth.service;

import com.example.eduhub.auth.domain.Employee;
import com.example.eduhub.auth.dto.LoginResponse;
import com.example.eduhub.auth.dto.UserResponse;
import com.example.eduhub.auth.repository.EmployeeRepository;
import com.example.eduhub.common.exception.NotFoundException;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 개발용 로그인과 현재 사용자 조회 (NFR-03, D-15). */
@Service
@Transactional(readOnly = true)
public class AuthService {

  static final String INVALID_CREDENTIALS = "사번 또는 비밀번호가 올바르지 않습니다";

  private final EmployeeRepository employeeRepository;
  private final PasswordEncoder passwordEncoder;
  private final TokenService tokenService;

  /** 없는 사번에도 같은 시간만큼 해시를 비교해, 응답 시간으로 사번 존재 여부를 알 수 없게 한다 */
  private final String dummyHash;

  public AuthService(
      EmployeeRepository employeeRepository,
      PasswordEncoder passwordEncoder,
      TokenService tokenService) {
    this.employeeRepository = employeeRepository;
    this.passwordEncoder = passwordEncoder;
    this.tokenService = tokenService;
    this.dummyHash = passwordEncoder.encode("not-a-real-password");
  }

  /** 사번이 없든 비밀번호가 틀리든 같은 401. 어느 쪽이 틀렸는지 알려 주지 않는다 */
  public LoginResponse login(String employeeNo, String password) {
    Optional<Employee> found = employeeRepository.findByEmployeeNo(employeeNo);
    String hash = found.map(Employee::getPasswordHash).orElse(null);
    boolean matches = passwordEncoder.matches(password, hash != null ? hash : dummyHash);
    if (found.isEmpty() || hash == null || !matches) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
    }
    Employee employee = found.get();
    return new LoginResponse(
        tokenService.issue(employee), tokenService.ttlSeconds(), UserResponse.from(employee));
  }

  public UserResponse me(Long employeeId) {
    return employeeRepository
        .findById(employeeId)
        .map(UserResponse::from)
        .orElseThrow(() -> new NotFoundException("사원을 찾을 수 없습니다: id=" + employeeId));
  }
}
