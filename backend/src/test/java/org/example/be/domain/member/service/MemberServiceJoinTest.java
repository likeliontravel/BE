package org.example.be.domain.member.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.example.be.domain.mail.service.MailService;
import org.example.be.domain.member.dto.request.MemberJoinReqBody;
import org.example.be.domain.member.entity.Member;
import org.example.be.domain.member.repository.MemberRepository;
import org.example.be.global.exception.BusinessException;
import org.example.be.global.exception.code.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@DisplayName("MemberService 회원가입 메일 인증 검증 단위 테스트")
@ExtendWith(MockitoExtension.class)
class MemberServiceJoinTest {

	private static final String EMAIL = "user@toleave.cloud";
	private static final MemberJoinReqBody REQ = new MemberJoinReqBody("투리브", EMAIL, "password123");

	@Mock
	private MemberRepository memberRepository;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private MailService mailService;

	@InjectMocks
	private MemberService memberService;

	@Test
	@DisplayName("메일 인증을 마치지 않았으면 가입되지 않는다")
	void join_notVerified_throwsAndDoesNotSave() {
		when(memberRepository.existsByEmail(EMAIL)).thenReturn(false);
		doThrow(new BusinessException(ErrorCode.MAIL_NOT_VERIFIED)).when(mailService).consumeVerified(EMAIL);

		assertThatThrownBy(() -> memberService.join(REQ))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode").isEqualTo(ErrorCode.MAIL_NOT_VERIFIED);
		verify(memberRepository, never()).save(any());
	}

	@Test
	@DisplayName("메일 인증을 마쳤으면 인증 플래그를 소비하고 회원을 저장한다")
	void join_verified_saves() {
		when(memberRepository.existsByEmail(EMAIL)).thenReturn(false);
		when(passwordEncoder.encode("password123")).thenReturn("encoded");
		when(memberRepository.save(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Member member = memberService.join(REQ);

		verify(mailService).consumeVerified(EMAIL);
		assertThat(member.getEmail()).isEqualTo(EMAIL);
	}

	@Test
	@DisplayName("이미 가입된 이메일이면 인증 플래그를 소비하지 않는다")
	void join_duplicate_doesNotConsumeFlag() {
		when(memberRepository.existsByEmail(EMAIL)).thenReturn(true);

		assertThatThrownBy(() -> memberService.join(REQ)).isInstanceOf(RuntimeException.class);
		verify(mailService, never()).consumeVerified(anyString());
	}
}
