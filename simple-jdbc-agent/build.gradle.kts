plugins {
    id("java")
    // ByteBuddy 라이브러리를 JAR 하나로 묶기 위한 플러그인
    id("com.gradleup.shadow") version "8.3.6" 
}

group = "com.example.agent"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    // 바이트코드 조작을 위한 ByteBuddy 의존성
    implementation("net.bytebuddy:byte-buddy:1.14.12")
}

tasks.jar {
    manifest {
        attributes(
            // JVM이 시작될 때 가장 먼저 실행할 클래스 지정
            "Premain-Class" to "com.example.agent.SimpleJdbcAgent",
            "Can-Redefine-Classes" to "true",
            "Can-Retransform-Classes" to "true"
        )
    }
}
