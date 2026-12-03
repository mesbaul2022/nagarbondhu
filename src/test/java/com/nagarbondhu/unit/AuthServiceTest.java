package com.nagarbondhu.unit;

import com.nagarbondhu.dto.request.LoginRequest;
import com.nagarbondhu.dto.request.RefreshTokenRequest;
import com.nagarbondhu.dto.request.RegisterRequest;
import com.nagarbondhu.dto.response.AuthResponse;
import com.nagarbondhu.entity.Role;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.RoleName;
import com.nagarbondhu.exception.DuplicateResourceException;
import com.nagarbondhu.exception.InvalidTokenException;
import com.nagarbondhu.repository.RoleRepository;
import com.nagarbondhu.repository.UserRepository;
import com.nagarbondhu.security.JwtService;
import com.nagarbondhu.security.UserPrincipal;
import com.nagarbondhu.service.AuthService;
import com.nagarbondhu.service.RefreshTokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerResident_encodesPasswordAndAssignsBuyerRole() {
        RegisterRequest request = RegisterRequest.builder()
                .name("Citizen Reporter")
                .email("  Resident@NagarBondhu.gov.bd ")
                .password("Resident@123")
                .phone("+880-1700-000004")
                .build();

        Role buyerRole = Role.builder()
                .id(3L)
                .name(RoleName.BUYER)
                .build();

        when(userRepository.existsByEmail("resident@nagarbondhu.gov.bd")).thenReturn(false);
        when(roleRepository.findByName(RoleName.BUYER)).thenReturn(Optional.of(buyerRole));
        when(passwordEncoder.encode("Resident@123")).thenReturn("$2a$10$encodedBcryptHash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });
        when(jwtService.generateToken(any(User.class))).thenReturn("mock-jwt-access-token");
        when(refreshTokenService.createRefreshToken(any(User.class))).thenReturn("mock-refresh-token");

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User persistedUser = userCaptor.getValue();

        assertEquals("resident@nagarbondhu.gov.bd", persistedUser.getEmail());
        assertEquals("$2a$10$encodedBcryptHash", persistedUser.getPassword());
        assertTrue(persistedUser.isActive());
        assertEquals(1, persistedUser.getRoles().size());
        assertTrue(persistedUser.getRoles().stream().anyMatch(r -> r.getName() == RoleName.BUYER));

        assertNotNull(response);
        assertEquals("mock-jwt-access-token", response.getAccessToken());
        assertEquals("mock-refresh-token", response.getRefreshToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(10L, response.getUserId());
        assertEquals(Set.of("BUYER"), response.getRoles());
    }

    @Test
    void registerResident_throwsDuplicateWhenEmailExists() {
        RegisterRequest request = RegisterRequest.builder()
                .name("Duplicate User")
                .email("resident@nagarbondhu.gov.bd")
                .password("Resident@123")
                .build();

        when(userRepository.existsByEmail("resident@nagarbondhu.gov.bd")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(request));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(roleRepository, passwordEncoder, jwtService, refreshTokenService);
    }

    @Test
    void login_returnsAccessAndRefreshTokens() {
        LoginRequest request = LoginRequest.builder()
                .email("ADMIN@nagarbondhu.gov.bd")
                .password("Admin@123")
                .build();

        Role adminRole = Role.builder().id(1L).name(RoleName.ADMIN).build();
        User adminUser = User.builder()
                .id(1L)
                .name("System Administrator")
                .email("admin@nagarbondhu.gov.bd")
                .password("$2a$10$hashed")
                .active(true)
                .roles(Set.of(adminRole))
                .build();

        UserPrincipal principal = new UserPrincipal(adminUser);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(jwtService.generateToken(adminUser)).thenReturn("jwt-admin-access-token");
        when(refreshTokenService.createRefreshToken(adminUser)).thenReturn("uuid-admin-refresh-token");

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("jwt-admin-access-token", response.getAccessToken());
        assertEquals("uuid-admin-refresh-token", response.getRefreshToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(1L, response.getUserId());
        assertEquals("admin@nagarbondhu.gov.bd", response.getEmail());
        assertEquals(Set.of("ADMIN"), response.getRoles());
    }

    @Test
    void refresh_rejectsExpiredOrRevokedToken() {
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("expired-or-invalid-token")
                .build();

        when(refreshTokenService.verifyRefreshToken("expired-or-invalid-token"))
                .thenThrow(new InvalidTokenException("Refresh token has expired"));

        assertThrows(InvalidTokenException.class, () -> authService.refresh(request));

        verify(refreshTokenService, never()).rotateRefreshToken(any());
        verifyNoInteractions(jwtService);
    }
}
