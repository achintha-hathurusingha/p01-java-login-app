package com.devops.store.security;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Optional;

import com.devops.store.auth.Role;
import com.devops.store.auth.User;
import com.devops.store.auth.UserRepository;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SecurityComponentsTest {

    private static final String TEST_SIGNING_KEY = generateEphemeralTestKey();

    private static String generateEphemeralTestKey() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    @Mock
    private UserRepository userRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void jwtServiceGeneratesValidatesAndRejectsShortSecrets() {
        assertThatThrownBy(() -> new JwtService("too-short", 60000))
                .isInstanceOf(IllegalStateException.class);

        JwtService jwtService = new JwtService(TEST_SIGNING_KEY, 60000);
        User user = new User();
        ReflectionTestUtils.setField(user, "id", 1L);
        user.setEmail("ada@devopsstore.local");
        user.setRole(Role.ADMIN);

        String token = jwtService.generateToken(user);
        assertThat(jwtService.isValid(token)).isTrue();
        assertThat(jwtService.extractEmail(token)).isEqualTo("ada@devopsstore.local");
        assertThat(jwtService.isValid("invalid.token.value")).isFalse();

        JwtService expiredService = new JwtService(TEST_SIGNING_KEY, -1000);
        String expired = expiredService.generateToken(user);
        assertThat(jwtService.isValid(expired)).isFalse();
    }

    @Test
    void customUserDetailsServiceLoadsUserOrThrows() {
        User user = new User();
        user.setEmail("ada@devopsstore.local");
        user.setPasswordHash("bcrypt-hash");
        user.setRole(Role.ADMIN);

        when(userRepository.findByEmailIgnoreCase("ada@devopsstore.local")).thenReturn(Optional.of(user));
        when(userRepository.findByEmailIgnoreCase("nobody@devopsstore.local")).thenReturn(Optional.empty());

        CustomUserDetailsService service = new CustomUserDetailsService(userRepository);
        UserDetails details = service.loadUserByUsername("ada@devopsstore.local");

        assertThat(details.getUsername()).isEqualTo("ada@devopsstore.local");
        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");

        assertThatThrownBy(() -> service.loadUserByUsername("nobody@devopsstore.local"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void jwtFilterPopulatesSecurityContextForValidBearerToken() throws Exception {
        JwtService jwtService = new JwtService(TEST_SIGNING_KEY, 60000);
        User user = new User();
        ReflectionTestUtils.setField(user, "id", 1L);
        user.setEmail("customer@devopsstore.local");
        user.setPasswordHash("hash");
        user.setRole(Role.CUSTOMER);

        when(userRepository.findByEmailIgnoreCase("customer@devopsstore.local")).thenReturn(Optional.of(user));

        CustomUserDetailsService uds = new CustomUserDetailsService(userRepository);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, uds);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(user));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName())
                .isEqualTo("customer@devopsstore.local");
    }

    @Test
    void jwtFilterIgnoresMissingOrInvalidHeader() throws Exception {
        JwtService jwtService = new JwtService(TEST_SIGNING_KEY, 60000);
        CustomUserDetailsService uds = new CustomUserDetailsService(userRepository);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, uds);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
