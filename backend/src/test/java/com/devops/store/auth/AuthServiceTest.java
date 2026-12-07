package com.devops.store.auth;

import java.util.Optional;

import com.devops.store.common.ConflictException;
import com.devops.store.common.ResourceNotFoundException;
import com.devops.store.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, authenticationManager, jwtService);
    }

    @Test
    void registerCreatesCustomerAndReturnsJwt() {
        var req = new AuthDtos.RegisterRequest("  Ada Lovelace ", " Ada@Example.COM ", "StrongPass123!");
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123!")).thenReturn("hashed-pw");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 10L);
            return u;
        });
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");

        AuthDtos.AuthResponse response = authService.register(req);

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.user().email()).isEqualTo("ada@example.com");
        assertThat(response.user().fullName()).isEqualTo("Ada Lovelace");
        assertThat(response.user().role()).isEqualTo(Role.CUSTOMER);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("hashed-pw");
    }

    @Test
    void registerThrowsConflictWhenEmailExists() {
        var req = new AuthDtos.RegisterRequest("Ada", "ada@example.com", "StrongPass123!");
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void loginAuthenticatesAndReturnsToken() {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", 5L);
        user.setEmail("ada@example.com");
        user.setFullName("Ada Lovelace");
        user.setRole(Role.CUSTOMER);

        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("signed-jwt");

        AuthDtos.AuthResponse res = authService.login(new AuthDtos.LoginRequest("ADA@example.com", "secret123"));

        verify(authenticationManager).authenticate(
                new UsernamePasswordAuthenticationToken("ada@example.com", "secret123")
        );
        assertThat(res.token()).isEqualTo("signed-jwt");
        assertThat(res.user().id()).isEqualTo(5L);
    }

    @Test
    void loginThrowsNotFoundIfUserMissingAfterAuth() {
        when(userRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new AuthDtos.LoginRequest("ghost@example.com", "secret123")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void currentUserReturnsProfile() {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", 7L);
        user.setEmail("admin@devopsstore.local");
        user.setFullName("Admin");
        user.setRole(Role.ADMIN);

        when(userRepository.findByEmailIgnoreCase("admin@devopsstore.local")).thenReturn(Optional.of(user));

        AuthDtos.UserProfile profile = authService.currentUser("admin@devopsstore.local");
        assertThat(profile.role()).isEqualTo(Role.ADMIN);
        assertThat(profile.fullName()).isEqualTo("Admin");
    }

    @Test
    void currentUserThrowsWhenMissing() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.currentUser("missing@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
