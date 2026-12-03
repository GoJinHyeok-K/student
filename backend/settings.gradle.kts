plugins {
    // JDK 21이 없으면 Gradle이 자동으로 받아 온다 (툴체인 자동 설치)
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "eduhub-backend"

// 사내 공통 모듈(7회차): Maven 저장소 대신 같은 저장소의 소스를 함께 빌드한다 (Gradle composite build).
// dependencies의 com.example.corp:corp-common 을 이 빌드의 결과로 자동 대체한다. 사내 저장소가 생기면 이 줄만 지운다
includeBuild("../libs/corp-common")
