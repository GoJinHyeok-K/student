import com.diffplug.spotless.LineEnding

plugins {
    java
    jacoco
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.spotless)
}

group = "com.example"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(libs.spring.boot.starter.web)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.data.jpa)
    // NFR-03: JWT 발급·검증은 Spring Security 리소스 서버 기본 기능을 쓴다 (직접 만든 필터 금지)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.oauth2.resource.server)
    implementation(libs.flyway.core)
    implementation(libs.flyway.database.postgresql)
    implementation(libs.springdoc.openapi.webmvc.ui)
    // 사내 공통 모듈: ApiResponse, BizException·ErrorCode, CurrentUser (D-22)
    implementation(libs.corp.common)
    runtimeOnly(libs.postgresql)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.security.test)
    testImplementation(libs.archunit.junit5)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// D-20: 화면 파일은 jar 밖(run/web)에서 서비스한다. 실수로 jar에 들어가지 않게 막는다
tasks.processResources {
    exclude("static/**", "public/**")
}

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}

// NFR-05: 커버리지 측정. 보고서는 build/reports/jacoco/test/html/index.html
jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        html.required = true
        xml.required = true
    }
}

// NFR-05: 도메인별 service 패키지의 라인 커버리지가 70% 미만이면 check 실패
tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            element = "PACKAGE"
            includes = listOf("com.example.eduhub.*.service")
            limit {
                counter = "LINE"
                minimum = "0.70".toBigDecimal()
            }
        }
    }
}

// NFR-05: 포맷 검사. 커밋 전에 ./gradlew spotlessApply 로 자동 정리한다
spotless {
    lineEndings = LineEnding.UNIX
    java {
        target("src/**/*.java")
        googleJavaFormat()
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
    // NFR-05: 사내 공통 모듈 테스트도 check에서 함께 돌린다 (composite build는 자동으로 돌리지 않는다)
    dependsOn(gradle.includedBuild("corp-common").task(":test"))
}
