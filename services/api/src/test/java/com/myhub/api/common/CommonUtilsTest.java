package com.myhub.api.common;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * common 工具类的纯单元测试（不起 Spring 上下文、不依赖数据库）。
 */
class CommonUtilsTest {

	@Test
	void maskPhone_keepsPrefixAndSuffix() {
		assertThat(MaskingUtils.maskPhone("13812345678")).isEqualTo("138****5678");
	}

	@Test
	void maskEmail_keepsDomainAndPartialLocal() {
		assertThat(MaskingUtils.maskEmail("admin@example.com")).isEqualTo("ad***@example.com");
		assertThat(MaskingUtils.maskEmail("ab@example.com")).isEqualTo("a***@example.com");
	}

	@Test
	void secureTokens_areUniqueAndFixedWidth() {
		String a = SecureTokens.randomToken();
		String b = SecureTokens.randomToken();
		assertThat(a).hasSize(43).isNotEqualTo(b);
		assertThat(SecureTokens.randomDigits6()).hasSize(6).matches("\\d{6}");
		assertThat(SecureTokens.sha256Hex("abc")).hasSize(64);
	}

	@Test
	void ttlJitter_staysWithinTenPercent() {
		Duration base = Duration.ofMinutes(10);
		for (int i = 0; i < 50; i++) {
			Duration jittered = Ttl.withJitter(base);
			assertThat(jittered).isBetween(Duration.ofMinutes(9), Duration.ofMinutes(11));
		}
	}

	@Test
	void snowflake_isMonotonicAndPositive() {
		SnowflakeIdGenerator generator = new SnowflakeIdGenerator(1);
		long previous = 0;
		for (int i = 0; i < 2000; i++) {
			long id = generator.nextId();
			assertThat(id).isGreaterThan(previous);
			previous = id;
		}
	}

	@Test
	void snowflake_rejectsInvalidWorkerId() {
		assertThatThrownBy(() -> new SnowflakeIdGenerator(1024)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new SnowflakeIdGenerator(-1)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void pageResult_normalizesPageAndSize() {
		assertThat(PageResult.normalizePage(0)).isEqualTo(1);
		assertThat(PageResult.normalizeSize(0)).isEqualTo(PageResult.DEFAULT_SIZE);
		assertThat(PageResult.normalizeSize(1000)).isEqualTo(PageResult.MAX_SIZE);
	}

}