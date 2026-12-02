package com.tradesettle;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "tradesettle.settlement.schedule.enabled=false")
class BackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
