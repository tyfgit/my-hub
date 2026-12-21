package com.myhub.api.system.auth;

import com.myhub.api.system.auth.domain.PasswordPolicy;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

class PasswordPolicyTest {

	@Test
	void validate_strongPassword_passes() {
		assertThatCode(() -> PasswordPolicy.validate("Passw0rdX")).doesNotThrowAnyException();
	}

	@Test
	void validate_tooShort_throwsWeakPassword() {
		assertThatThrownBy(() -> PasswordPolicy.validate("abc1234")).isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.WEAK_PASSWORD));
	}

	@Test
	void validate_missingDigit_throwsWeakPassword() {
		assertThatThrownBy(() -> PasswordPolicy.validate("abcdefgh")).isInstanceOf(BusinessException.class);
	}

	@Test
	void validate_containsWhitespace_throwsWeakPassword() {
		assertThatThrownBy(() -> PasswordPolicy.validate("pass word1")).isInstanceOf(BusinessException.class);
	}

	@Test
	void validate_weakListedPassword_throwsWeakPassword() {
		assertThatThrownBy(() -> PasswordPolicy.validate("password1")).isInstanceOf(BusinessException.class);
	}

	@Test
	void validateUsername_normalizesCaseAndRejectsInvalid() {
		assertThat(PasswordPolicy.validateUsername("Alice_01")).isEqualTo("alice_01");
		assertThatThrownBy(() -> PasswordPolicy.validateUsername("ab")).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> PasswordPolicy.validateUsername("bad-name")).isInstanceOf(BusinessException.class);
	}

}