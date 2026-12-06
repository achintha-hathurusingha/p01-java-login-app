package com.devops.p01;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class LoginAppApplicationTests {

    @Test
    void contextLoads() {
    }

    @Test
    void calculationTest() {
        assertEquals(8, 5 + 3);
    }
}
