// libs/corp-common/build.gradle.kts
// 좌표: com.example.corp:corp-common:1.0.0 — 사내 Maven 저장소가 생겨도 쓰는 쪽 코드는 그대로
plugins {
    `java-library`
}

group = "com.example.corp"
version = "1.0.0"
java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

repositories { mavenCentral() }

dependencies {
    // Spring 버전은 쓰는 쪽(EduHub: Spring Boot 3.5)과 맞춘다. compileOnly: 실제 라이브러리는 쓰는 앱이 가져온다
    compileOnly(platform("org.springframework.boot:spring-boot-dependencies:3.5.7"))
    compileOnly("org.springframework.boot:spring-boot-autoconfigure")
    compileOnly("org.springframework:spring-webmvc")
    compileOnly("org.springframework.security:spring-security-oauth2-jose")
    compileOnly("jakarta.servlet:jakarta.servlet-api")
    compileOnly("org.slf4j:slf4j-api")

    testImplementation(platform("org.springframework.boot:spring-boot-dependencies:3.5.7"))
    testImplementation("org.springframework.boot:spring-boot-starter-web")
    testImplementation("org.springframework.boot:spring-boot-starter-validation")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-oauth2-jose")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test { useJUnitPlatform() }
