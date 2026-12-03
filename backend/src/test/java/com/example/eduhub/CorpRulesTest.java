package com.example.eduhub;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.example.corp.common.api.ApiResponse;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import org.springframework.web.bind.annotation.RestController;

/**
 * 사내 공통 모듈(corp-common) 규칙 (D-22).
 *
 * <p>ApiResponse·RuntimeException 규칙은 FreezingArchRule로 건다: 기존 API의 위반은
 * src/test/resources/archunit-frozen 에 기록되어 통과하고, 새로 만든 API의 위반만 실패한다. 기존 API를 전환하면 기록에서 자동으로 빠진다.
 * 기록을 손으로 늘리지 않는다.
 */
@AnalyzeClasses(
    packages = "com.example.eduhub",
    importOptions = ImportOption.DoNotIncludeTests.class)
class CorpRulesTest {

  @ArchTest
  static final ArchRule controllers_return_api_response =
      FreezingArchRule.freeze(
          methods()
              .that()
              .areDeclaredInClassesThat()
              .areAnnotatedWith(RestController.class)
              .and()
              .arePublic()
              .should()
              .haveRawReturnType(ApiResponse.class)
              .because("모든 API는 ApiResponse로 감싸 반환한다 (corp-common)"));

  @ArchTest
  static final ArchRule no_raw_runtime_exception =
      FreezingArchRule.freeze(
          noClasses()
              .that()
              .resideInAPackage("..eduhub..")
              .should()
              .callConstructor(RuntimeException.class, String.class)
              .because("업무 오류는 BizException(ErrorCode)를 쓴다 (corp-common)"));

  @ArchTest
  static final ArchRule controllers_do_not_use_repositories =
      noClasses()
          .that()
          .areAnnotatedWith(RestController.class)
          .should()
          .dependOnClassesThat()
          .haveSimpleNameEndingWith("Repository")
          .because("Controller → Service → Repository 계층 규칙");
}
