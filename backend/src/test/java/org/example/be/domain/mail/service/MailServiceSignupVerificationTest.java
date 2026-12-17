package org.example.be.domain.mail.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.concurrent.TimeUnit;

import org.example.be.domain.mail.dto.MailVerifyReqBody;
import org.example.be.global.exception.BusinessException;
import org.example.be.global.exception.code.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@DisplayName("MailService 회원가입 메일 인증 완료 플래그 단위 테스트")
@ExtendWith(MockitoExtension.class)
class MailServiceSignupVerificationTest {

	private static final String EMAIL = "user@toleave.cloud";
	private static final String VERIFIED_KEY = "mail:verified:" + EMAIL;

	@Mock
	private StringRedisTemplate stringRedisTemplate;
	@Mock
	private ValueOperations<String, String> valueOperations;

	@InjectMocks
	private MailService mailService;

	@BeforeEach
	void setUp() {
		lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
	}

	@Test
	@DisplayName("회원가입 인증 코드가 맞으면 인증 완료 플래그를 30분 TTL로 저장한다")
	void verifySignupCode_success_savesVerifiedFlag() {
		when(valueOperations.get(EMAIL)).thenReturn("123456");

		boolean result = mailService.verifySignupCode(new MailVerifyReqBody(EMAIL, "123456"));

		assertThat(result).isTrue();
		verify(stringRedisTemplate).delete(EMAIL);
		verify(valueOperations).set(VERIFIED_KEY, "true", 30, TimeUnit.MINUTES);
	}

	@Test
	@DisplayName("회원가입 인증 코드가 틀리면 인증 완료 플래그를 저장하지 않는다")
	void verifySignupCode_mismatch_doesNotSaveFlag() {
		when(valueOperations.get(EMAIL)).thenReturn("123456");

		assertThatThrownBy(() -> mailService.verifySignupCode(new MailVerifyReqBody(EMAIL, "000000")))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(ErrorCode.MAIL_CODE_MISMATCH);
		verify(valueOperations, never()).set(eq(VERIFIED_KEY), anyString(), anyLong(), any(TimeUnit.class));
	}

	@Test
	@DisplayName("비밀번호 재설정용 verifyCode는 인증 완료 플래그를 남기지 않는다")
	void verifyCode_doesNotSaveFlag() {
		when(valueOperations.get(EMAIL)).thenReturn("123456");

		mailService.verifyCode(new MailVerifyReqBody(EMAIL, "123456"));

		verify(valueOperations, never()).set(eq(VERIFIED_KEY), anyString(), anyLong(), any(TimeUnit.class));
	}

	@Test
	@DisplayName("인증 완료 플래그가 있으면 소비(삭제)하고 통과한다")
	void consumeVerified_flagExists_passes() {
		when(stringRedisTemplate.delete(VERIFIED_KEY)).thenReturn(true);

		assertThatCode(() -> mailService.consumeVerified(EMAIL)).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("인증 완료 플래그가 없으면 MAIL_NOT_VERIFIED 예외를 던진다")
	void consumeVerified_noFlag_throws() {
		when(stringRedisTemplate.delete(VERIFIED_KEY)).thenReturn(false);

		assertThatThrownBy(() -> mailService.consumeVerified(EMAIL))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(ErrorCode.MAIL_NOT_VERIFIED);
	}
}
