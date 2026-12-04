package com.nagarbondhu.unit;

import com.nagarbondhu.dto.request.UserStatusRequest;
import com.nagarbondhu.dto.response.UserResponse;
import com.nagarbondhu.entity.Role;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.RoleName;
import com.nagarbondhu.exception.ResourceNotFoundException;
import com.nagarbondhu.repository.RefreshTokenRepository;
import com.nagarbondhu.repository.RoleRepository;
import com.nagarbondhu.repository.UserRepository;
import com.nagarbondhu.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void updateStatus_blocksUserSuccessfully() {
        Role buyerRole = Role.builder().id(3L).name(RoleName.BUYER).build();
        User user = User.builder()
                .id(4L)
                .name("Citizen Reporter")
                .email("resident@nagarbondhu.gov.bd")
                .phone("+880-1700-000004")
                .active(true)
                .roles(Set.of(buyerRole))
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findById(4L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserStatusRequest request = UserStatusRequest.builder().active(false).build();
        UserResponse response = userService.updateStatus(4L, request);

        assertNotNull(response);
        assertFalse(response.isActive());
        assertFalse(user.isActive());
        verify(userRepository).save(user);
    }

    @Test
    void getById_throwsNotFoundWhenMissing() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(999L));

        verify(userRepository).findById(999L);
    }

    @Test
    void deleteUser_removesTokensAndUser() {
        User user = User.builder()
                .id(7L)
                .name("Blocked User")
                .email("blocked@nagarbondhu.gov.bd")
                .active(false)
                .build();

        when(userRepository.findById(7L)).thenReturn(Optional.of(user));

        userService.deleteUser(7L);

        InOrder inOrder = inOrder(refreshTokenRepository, userRepository);
        inOrder.verify(refreshTokenRepository).deleteByUser(user);
        inOrder.verify(userRepository).delete(user);
    }
}
