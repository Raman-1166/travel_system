package com.travel;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.travel.dto.GoogleCompleteRequest;
import com.travel.dto.GoogleLoginRequest;
import com.travel.entity.User;
import com.travel.enums.Role;
import com.travel.repository.UserRepository;
import com.travel.service.GoogleTokenVerifierService;
import com.travel.service.UserService;
import com.travel.util.JwtUtil;

@ExtendWith(MockitoExtension.class)
class GoogleAuthTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private GoogleTokenVerifierService googleTokenVerifierService;

    @InjectMocks
    private UserService userService;

    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        ReflectionTestUtils.setField(userService, "passwordEncoder", passwordEncoder);

        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "configuredSecret", "unit-test-only-signing-key-not-used-in-prod-123456");
        jwtUtil.init();
    }

    private GoogleLoginRequest requestWith(String credential) {
        GoogleLoginRequest req = new GoogleLoginRequest();
        req.setCredential(credential);
        return req;
    }

    @Test
    void newGoogleUserPromptsForDetailsWithoutSaving() {
        when(googleTokenVerifierService.verify("valid-id-token"))
                .thenReturn(new GoogleTokenVerifierService.VerifiedGoogleUser("newuser@gmail.com", "New User"));
        when(userRepository.findByEmailIgnoreCase("newuser@gmail.com")).thenReturn(Optional.empty());

        Map<String, Object> result = userService.googleLogin(requestWith("valid-id-token"));

        assertEquals(Boolean.TRUE, result.get("needsDetails"));
        assertEquals("newuser@gmail.com", result.get("email"));
        assertEquals("New User", result.get("name"));
        assertNull(result.get("token"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void completeGoogleRegistrationCreatesActiveEmployeeAndReturnsJwt() {
        when(googleTokenVerifierService.verify("valid-id-token"))
                .thenReturn(new GoogleTokenVerifierService.VerifiedGoogleUser("newuser@gmail.com", "Google Name"));
        when(userRepository.findByEmailIgnoreCase("newuser@gmail.com")).thenReturn(Optional.empty());

        GoogleCompleteRequest completeReq = new GoogleCompleteRequest();
        completeReq.setCredential("valid-id-token");
        completeReq.setName("  Updated Full Name  ");
        completeReq.setDepartment("  Engineering  ");

        Map<String, Object> result = userService.completeGoogleRegistration(completeReq);

        assertEquals("EMPLOYEE", result.get("role"));
        assertEquals("newuser@gmail.com", result.get("email"));
        assertEquals("Updated Full Name", result.get("name"));
        String token = (String) result.get("token");
        assertNotNull(token);
        assertTrue(JwtUtil.validateToken(token));
        assertEquals("newuser@gmail.com", JwtUtil.extractEmail(token));
        assertEquals("EMPLOYEE", JwtUtil.extractRole(token));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("newuser@gmail.com", saved.getEmail());
        assertEquals("Updated Full Name", saved.getName());
        assertEquals(Role.EMPLOYEE, saved.getRole());
        assertTrue(saved.isActive());
        assertEquals("Engineering", saved.getDepartment());
        assertTrue(saved.getPassword().startsWith("$2"));
    }

    @Test
    void completeGoogleRegistrationRejectsAlreadyExistingEmail() {
        User existing = new User();
        existing.setId(9L);
        existing.setEmail("exists@gmail.com");
        existing.setRole(Role.EMPLOYEE);
        existing.setActive(true);

        when(googleTokenVerifierService.verify("valid-id-token"))
                .thenReturn(new GoogleTokenVerifierService.VerifiedGoogleUser("exists@gmail.com", "Existing"));
        when(userRepository.findByEmailIgnoreCase("exists@gmail.com")).thenReturn(Optional.of(existing));

        GoogleCompleteRequest completeReq = new GoogleCompleteRequest();
        completeReq.setCredential("valid-id-token");
        completeReq.setName("Existing");
        completeReq.setDepartment("Sales");

        assertThrows(IllegalStateException.class, () ->
                userService.completeGoogleRegistration(completeReq));
        verify(userRepository, never()).save(any());
    }

    @Test
    void existingInactiveGoogleUserIsBlockedWithDisabledException() {
        User inactive = new User();
        inactive.setId(2L);
        inactive.setEmail("pending@gmail.com");
        inactive.setRole(Role.EMPLOYEE);
        inactive.setActive(false);

        when(googleTokenVerifierService.verify("valid-id-token"))
                .thenReturn(new GoogleTokenVerifierService.VerifiedGoogleUser("pending@gmail.com", "Pending"));
        when(userRepository.findByEmailIgnoreCase("pending@gmail.com")).thenReturn(Optional.of(inactive));

        assertThrows(DisabledException.class, () ->
                userService.googleLogin(requestWith("valid-id-token")));
        verify(userRepository, never()).save(any());
    }

    @Test
    void existingActiveGoogleUserGetsAppJwtPreservingRole() {
        User manager = new User();
        manager.setId(3L);
        manager.setEmail("mgr@gmail.com");
        manager.setName("Team Manager");
        manager.setRole(Role.MANAGER);
        manager.setActive(true);

        when(googleTokenVerifierService.verify("valid-id-token"))
                .thenReturn(new GoogleTokenVerifierService.VerifiedGoogleUser("mgr@gmail.com", "Changed Name"));
        when(userRepository.findByEmailIgnoreCase("mgr@gmail.com")).thenReturn(Optional.of(manager));

        Map<String, Object> result = userService.googleLogin(requestWith("valid-id-token"));

        assertEquals("MANAGER", result.get("role"));
        assertEquals("mgr@gmail.com", result.get("email"));
        assertEquals("Team Manager", result.get("name"));
        String token = (String) result.get("token");
        assertNotNull(token);
        assertTrue(JwtUtil.validateToken(token));
        assertEquals("mgr@gmail.com", JwtUtil.extractEmail(token));
        assertEquals("MANAGER", JwtUtil.extractRole(token));
        verify(userRepository, never()).save(any());
    }

    @Test
    void verifierFailsClearlyWhenClientIdMissingOrTokenBlank() {
        GoogleTokenVerifierService verifier = new GoogleTokenVerifierService();
        ReflectionTestUtils.setField(verifier, "configuredClientId", "");
        assertThrows(IllegalStateException.class, () -> verifier.verify("abc"));

        ReflectionTestUtils.setField(verifier, "configuredClientId", "test-client-id.apps.googleusercontent.com");
        assertThrows(IllegalArgumentException.class, () -> verifier.verify("   "));
        assertEquals("Invalid Google token",
                assertThrows(IllegalArgumentException.class, () -> verifier.verify("not.a.real.token")).getMessage());
    }
}
