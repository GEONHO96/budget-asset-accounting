package com.arca;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ArcaApplicationTests {

    @Test
    void contextLoads() {
        // Spring ApplicationContext 부팅 가능 여부 검증.
        // Flyway 마이그레이션, JPA 엔티티-스키마 매핑 검증도 이 테스트로 커버됨.
    }
}
