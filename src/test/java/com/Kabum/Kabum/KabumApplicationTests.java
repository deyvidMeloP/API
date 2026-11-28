package com.Kabum.Kabum;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;

@Tag("postgres")
@ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named = "KABUM_ISOLATED_DATABASE", matches = "true")
@SpringBootTest
class KabumApplicationTests {

	@Test
	void contextLoads() {
	}

}
