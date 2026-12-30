package com.travel.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.travel.dto.CreateUserRequest;
import com.travel.dto.GoogleCompleteRequest;
import com.travel.dto.GoogleLoginRequest;
import com.travel.dto.LoginRequest;
import com.travel.dto.LoginResponse;
import com.travel.dto.RegisterRequest;
import com.travel.dto.UserResponse;
import com.travel.entity.User;
import com.travel.enums.Role;
import com.travel.repository.UserRepository;
import com.travel.util.JwtUtil;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private GoogleTokenVerifierService googleTokenVerifierService;

    public UserResponse createUser(CreateUserRequest request) {

        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new RuntimeException("Email already exists");
        }

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole());
        user.setDepartment(request.getDepartment());
        user.setActive(true);

        userRepository.save(user);

        return mapToDTO(user);
    }

    public Map<String, Object> register(RegisterRequest request) {

        String name = request.getName() != null ? request.getName().trim() : null;
        String email = request.getEmail() != null ? request.getEmail().trim().toLowerCase(Locale.ROOT) : null;
        String password = request.getPassword() != null ? request.getPassword().trim() : null;
        String department = request.getDepartment() != null ? request.getDepartment().trim() : null;

        if (name == null || name.isBlank()) {
            throw new IllegalStateException("Name is required");
        }
        if (email == null || email.isBlank()) {
            throw new IllegalStateException("Email is required");
        }
        if (password == null || password.length() < 8) {
            throw new IllegalStateException("Password must be at least 8 characters");
        }
        if (department == null || department.isBlank()) {
            throw new IllegalStateException("Department is required");
        }

        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new IllegalStateException("Email already exists");
        }

        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(Role.EMPLOYEE);
        user.setDepartment(department);
        user.setActive(true);

        try {
            userRepository.save(user);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException("Email already exists");
        }

        return Map.of(
                "message", "Account created successfully. You can sign in now.",
                "user", mapToDTO(user)
        );
    }

    public LoginResponse login(LoginRequest request) {

        String email = request.getEmail() != null
                ? request.getEmail().trim()
                : null;

        String password = request.getPassword() != null
                ? request.getPassword().trim()
                : null;

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));

        boolean passwordMatches = password != null && passwordEncoder.matches(
                password,
                user.getPassword()
        );

        if (!passwordMatches) {
            throw new IllegalArgumentException("Invalid credentials");
        }

        if (!user.isActive()) {
            throw new DisabledException("Account has been deactivated by an administrator.");
        }

        String token = JwtUtil.generateToken(
        	    user.getEmail(),
        	    user.getRole().name() 
        	);

        return new LoginResponse(
                token,
                user.getRole().name(),
                user.getEmail(),
                user.getName()
        );
    }

    public Map<String, Object> googleLogin(GoogleLoginRequest request) {
        GoogleTokenVerifierService.VerifiedGoogleUser googleUser =
                googleTokenVerifierService.verify(request.getCredential());

        Optional<User> existing = userRepository.findByEmailIgnoreCase(googleUser.email());
        if (existing.isPresent()) {
            User user = existing.get();
            if (!user.isActive()) {
                throw new DisabledException("Account has been deactivated by an administrator.");
            }

            String token = JwtUtil.generateToken(
                    user.getEmail(),
                    user.getRole().name()
            );

            return Map.of(
                    "token", token,
                    "role", user.getRole().name(),
                    "email", user.getEmail(),
                    "name", user.getName()
            );
        }

        return Map.of(
                "needsDetails", true,
                "email", googleUser.email(),
                "name", googleUser.name(),
                "message", "Please complete your details to continue"
        );
    }

    public Map<String, Object> completeGoogleRegistration(GoogleCompleteRequest request) {
        GoogleTokenVerifierService.VerifiedGoogleUser googleUser =
                googleTokenVerifierService.verify(request.getCredential());

        Optional<User> existing = userRepository.findByEmailIgnoreCase(googleUser.email());
        if (existing.isPresent()) {
            User user = existing.get();
            if (!user.isActive()) {
                throw new DisabledException("Account has been deactivated by an administrator.");
            }
            throw new IllegalStateException("Account already exists. Please sign in with Google.");
        }

        String name = request.getName() != null ? request.getName().trim() : null;
        String department = request.getDepartment() != null ? request.getDepartment().trim() : null;

        if (name == null || name.isBlank()) {
            throw new IllegalStateException("Name is required");
        }
        if (department == null || department.isBlank()) {
            throw new IllegalStateException("Department is required");
        }

        User newUser = new User();
        newUser.setName(name);
        newUser.setEmail(googleUser.email());
        newUser.setPassword(passwordEncoder.encode(UUID.randomUUID().toString() + UUID.randomUUID()));
        newUser.setRole(Role.EMPLOYEE);
        newUser.setDepartment(department);
        newUser.setActive(true);

        try {
            userRepository.save(newUser);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException("Account already exists. Please sign in with Google.");
        }

        String token = JwtUtil.generateToken(
                newUser.getEmail(),
                newUser.getRole().name()
        );

        return Map.of(
                "token", token,
                "role", newUser.getRole().name(),
                "email", newUser.getEmail(),
                "name", newUser.getName(),
                "message", "Account created successfully",
                "user", mapToDTO(newUser)
        );
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public UserResponse getUserById(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return mapToDTO(user);
    }

    public UserResponse updateUser(Long id, CreateUserRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        user.setName(request.getName());
        user.setEmail(request.getEmail());

        if (request.getPassword() != null && !request.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        user.setRole(request.getRole());
        user.setDepartment(request.getDepartment());

        userRepository.save(user);

        return mapToDTO(user);
    }

    public String deleteUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        userRepository.delete(user);

        return "User deleted successfully";
    }

    public String disableUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        user.setActive(false);
        userRepository.save(user);

        return "User disabled successfully";
    }

    private UserResponse mapToDTO(User user) {

        UserResponse dto = new UserResponse();
        dto.setId(user.getId());
        dto.setName(user.getName());
        dto.setEmail(user.getEmail());
        dto.setRole(user.getRole() != null ? user.getRole().name() : null);
        dto.setDepartment(user.getDepartment());
        dto.setActive(user.isActive());

        return dto;
    }
}
