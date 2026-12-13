package com.learnjava.skillswapapi.service;

import com.learnjava.skillswapapi.dto.auth.AuthResponse;
import com.learnjava.skillswapapi.dto.auth.LoginRequest;
import com.learnjava.skillswapapi.dto.auth.RegisterRequest;
import com.learnjava.skillswapapi.entity.RequestStatus;
import com.learnjava.skillswapapi.entity.Role;
import com.learnjava.skillswapapi.entity.User;
import com.learnjava.skillswapapi.exception.ConflictException;
import com.learnjava.skillswapapi.exception.NotFoundException;
import com.learnjava.skillswapapi.repository.ExchangeRequestRepository;
import com.learnjava.skillswapapi.repository.ProfileRepository;
import com.learnjava.skillswapapi.repository.UserRepository;
import com.learnjava.skillswapapi.security.AuthenticatedUser;
import com.learnjava.skillswapapi.security.JwtService;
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

import java.util.List;
import java.util.Optional;

import static com.learnjava.skillswapapi.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock ProfileRepository profileRepository;
    @Mock ExchangeRequestRepository requestRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock AuthenticationManager authenticationManager;
    @Mock JwtService jwtService;

    @InjectMocks AuthService authService;

    @Test
    void registerStoresATidyEmailAndAHashedPassword() {
        when(userRepository.existsByEmail("ann@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed!");
        when(userRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        when(jwtService.issueToken(any())).thenReturn("a.jwt.token");

        AuthResponse response = authService.register(
                new RegisterRequest(" Ann ", " Perera ", "  Ann@Example.COM ", "secret123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("ann@example.com");
        assertThat(saved.getValue().getFirstName()).isEqualTo("Ann");
        assertThat(saved.getValue().getPasswordHash()).as("never the raw password").isEqualTo("hashed!");
        assertThat(saved.getValue().getRole()).as("sign-up can never create an admin").isEqualTo(Role.USER);

        assertThat(response.token()).isEqualTo("a.jwt.token");
        assertThat(response.user().profileCompleted()).isFalse();
    }

    @Test
    void registerRefusesAnEmailThatIsAlreadyTaken() {
        when(userRepository.existsByEmail("ann@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Ann", "Perera", "ANN@example.com", "secret123")))
                .isInstanceOf(ConflictException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginChecksTheLowerCasedEmailAndReturnsAToken() {
        User ann = user(1L, "Ann");
        AuthenticatedUser principal = AuthenticatedUser.from(ann);
        Authentication authenticated = new UsernamePasswordAuthenticationToken(principal, null, List.of());
        ArgumentCaptor<Authentication> attempt = ArgumentCaptor.forClass(Authentication.class);
        when(authenticationManager.authenticate(attempt.capture())).thenReturn(authenticated);
        when(jwtService.issueToken(principal)).thenReturn("a.jwt.token");
        when(userRepository.findById(1L)).thenReturn(Optional.of(ann));
        when(profileRepository.existsById(1L)).thenReturn(true);
        when(requestRepository.countByRecipientIdAndStatus(1L, RequestStatus.PENDING)).thenReturn(3L);

        AuthResponse response = authService.login(new LoginRequest(" ANN@example.com", "secret123"));

        assertThat(attempt.getValue().getName()).isEqualTo("ann@example.com");
        assertThat(response.token()).isEqualTo("a.jwt.token");
        assertThat(response.user().pendingIncomingRequests()).isEqualTo(3L);
    }

    @Test
    void currentUserFailsForADeletedAccount() {
        when(userRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.currentUser(7L)).isInstanceOf(NotFoundException.class);
    }
}
