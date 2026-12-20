package com.myhub.api;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Spring Modulith 模块边界验证：循环依赖、内部包访问在 mvnw test 即失败（BE-5）。
 */
class ModulithTest {

	@Test
	void verifiesModuleStructure() {
		ApplicationModules.of(MyHubApiApplication.class).verify();
	}

}