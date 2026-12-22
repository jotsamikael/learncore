package com.dodibo.learncore;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Boots the full application on in-memory H2 (profile "test"). This validates every entity
 * mapping and every derived/JPQL repository query, and runs DataSeeder.
 */
@SpringBootTest
@ActiveProfiles("test")
class LearncoreApplicationTests {

	@Test
	void contextLoads() {
	}

}
