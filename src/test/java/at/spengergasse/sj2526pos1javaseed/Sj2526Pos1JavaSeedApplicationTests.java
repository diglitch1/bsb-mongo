package at.spengergasse.sj2526pos1javaseed;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestContainersConfiguration.class)
class Sj2526Pos1JavaSeedApplicationTests {

    @Test
    void contextLoads() {}
}
