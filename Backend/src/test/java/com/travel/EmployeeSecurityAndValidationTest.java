package com.travel;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.travel.dto.CreateTravelRequestDTO;
import com.travel.dto.ExpenseDTO;
import com.travel.dto.ProfileUpdateDTO;
import com.travel.entity.Expense;
import com.travel.entity.TravelPolicy;
import com.travel.entity.TravelRequest;
import com.travel.entity.User;
import com.travel.enums.ExpenseCategory;
import com.travel.enums.RequestStatus;
import com.travel.enums.Role;
import com.travel.repository.ExpenseRepository;
import com.travel.repository.ItineraryRepository;
import com.travel.repository.TravelPolicyRepository;
import com.travel.repository.TravelRequestRepository;
import com.travel.repository.UserRepository;
import com.travel.service.EmployeeService;
import com.travel.service.ExpenseService;
import com.travel.util.JwtUtil;

@ExtendWith(MockitoExtension.class)
class EmployeeSecurityAndValidationTest {

    @Mock
    private TravelRequestRepository travelRequestRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private TravelPolicyRepository travelPolicyRepository;

    @Mock
    private ItineraryRepository itineraryRepository;

    @InjectMocks
    private EmployeeService employeeService;

    @InjectMocks
    private ExpenseService expenseService;

    private PasswordEncoder passwordEncoder;
    private User owner;
    private User attacker;
    private String ownerToken;
    private String attackerToken;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        ReflectionTestUtils.setField(employeeService, "passwordEncoder", passwordEncoder);

        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "configuredSecret", "unit-test-only-signing-key-not-used-in-prod-123456");
        jwtUtil.init();

        owner = new User();
        owner.setId(1L);
        owner.setName("Owner User");
        owner.setEmail("owner@test.com");
        owner.setPassword(passwordEncoder.encode("OldPassword123"));
        owner.setRole(Role.ADMIN);
        owner.setActive(true);

        attacker = new User();
        attacker.setId(2L);
        attacker.setName("Other User");
        attacker.setEmail("other@test.com");
        attacker.setPassword(passwordEncoder.encode("OtherPass123"));
        attacker.setRole(Role.EMPLOYEE);
        attacker.setActive(true);

        ownerToken = "Bearer " + JwtUtil.generateToken(owner.getEmail(), owner.getRole().name());
        attackerToken = "Bearer " + JwtUtil.generateToken(attacker.getEmail(), attacker.getRole().name());
    }

    private CreateTravelRequestDTO validRequestDto(double budget, LocalDate start, LocalDate end, String status) {
        CreateTravelRequestDTO dto = new CreateTravelRequestDTO();
        dto.setSource("Pune");
        dto.setDestination("Delhi");
        dto.setPurpose("Business");
        dto.setStartDate(start);
        dto.setEndDate(end);
        dto.setBudget(budget);
        dto.setTransportMode("Flight");
        dto.setAccommodation("Hotel");
        dto.setStatus(status);
        return dto;
    }

    @Test
    void nonOwnerOperationsThrowAccessDeniedExceptionInsteadOfUnauthorizedString() {
        TravelRequest req = new TravelRequest();
        req.setId(10L);
        req.setUser(owner);
        req.setStatus(RequestStatus.DRAFT);

        Expense exp = new Expense();
        exp.setId(20L);
        exp.setUser(owner);

        when(userRepository.findByEmail("other@test.com")).thenReturn(Optional.of(attacker));
        when(travelRequestRepository.findById(10L)).thenReturn(Optional.of(req));
        when(expenseRepository.findById(20L)).thenReturn(Optional.of(exp));

        assertThrows(AccessDeniedException.class, () -> employeeService.deleteRequest(10L, attackerToken));
        assertThrows(AccessDeniedException.class, () -> employeeService.startTravel(10L, attackerToken));
        assertThrows(AccessDeniedException.class, () -> employeeService.completeTravel(10L, attackerToken));
        assertThrows(AccessDeniedException.class, () -> expenseService.submitExpense(20L, 2L));
        assertThrows(AccessDeniedException.class, () -> expenseService.deleteExpense(20L, 2L));
    }

    @Test
    void profileChangePasswordValidatesCurrentPasswordAndLength() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        String originalHash = owner.getPassword();

        // Wrong current password
        ProfileUpdateDTO wrong = new ProfileUpdateDTO();
        wrong.setCurrentPassword("WrongPass123");
        wrong.setNewPassword("NewStrongPass123");
        assertThrows(IllegalStateException.class, () -> employeeService.updateProfile(1L, wrong));
        assertEquals(originalHash, owner.getPassword());

        // Missing current password
        ProfileUpdateDTO missingCurr = new ProfileUpdateDTO();
        missingCurr.setNewPassword("NewStrongPass123");
        assertThrows(IllegalStateException.class, () -> employeeService.updateProfile(1L, missingCurr));

        // Padded short new password
        ProfileUpdateDTO shortNew = new ProfileUpdateDTO();
        shortNew.setCurrentPassword("OldPassword123");
        shortNew.setNewPassword("  1234567  ");
        assertThrows(IllegalStateException.class, () -> employeeService.updateProfile(1L, shortNew));

        // Valid password change
        ProfileUpdateDTO valid = new ProfileUpdateDTO();
        valid.setName("Updated Admin");
        valid.setCurrentPassword("OldPassword123");
        valid.setNewPassword("  NewStrongPass123  ");
        assertEquals("Profile updated", employeeService.updateProfile(1L, valid));
        assertEquals("Updated Admin", owner.getName());
        assertTrue(passwordEncoder.matches("NewStrongPass123", owner.getPassword()));
        assertFalse(passwordEncoder.matches("OldPassword123", owner.getPassword()));
    }

    @Test
    void profileUpdateWithoutPasswordFieldsLeavesPasswordUnchanged() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        String originalHash = owner.getPassword();

        ProfileUpdateDTO nameOnly = new ProfileUpdateDTO();
        nameOnly.setName("Only Name Changed");
        assertEquals("Profile updated", employeeService.updateProfile(1L, nameOnly));
        assertEquals("Only Name Changed", owner.getName());
        assertEquals(originalHash, owner.getPassword());
    }

    @Test
    void rejectsInvalidBudgetAndEndDateBeforeStartDate() {
        LocalDate start = LocalDate.of(2027, 8, 10);
        LocalDate beforeStart = LocalDate.of(2027, 8, 1);
        LocalDate end = LocalDate.of(2027, 8, 12);

        assertThrows(IllegalStateException.class, () ->
                employeeService.createRequest(validRequestDto(-500, start, end, "DRAFT"), ownerToken));
        assertThrows(IllegalStateException.class, () ->
                employeeService.createRequest(validRequestDto(0, start, end, "DRAFT"), ownerToken));
        assertThrows(IllegalStateException.class, () ->
                employeeService.createRequest(validRequestDto(Double.NaN, start, end, "DRAFT"), ownerToken));
        assertThrows(IllegalStateException.class, () ->
                employeeService.createRequest(validRequestDto(5000, start, beforeStart, "DRAFT"), ownerToken));

        TravelRequest existingDraft = new TravelRequest();
        existingDraft.setId(55L);
        existingDraft.setUser(owner);
        existingDraft.setStatus(RequestStatus.DRAFT);
        when(userRepository.findByEmailIgnoreCase("owner@test.com")).thenReturn(Optional.of(owner));
        when(travelRequestRepository.findById(55L)).thenReturn(Optional.of(existingDraft));

        assertThrows(IllegalStateException.class, () ->
                employeeService.editDraftRequest(55L, validRequestDto(-100, start, end, "DRAFT"), "owner@test.com"));
        assertThrows(IllegalStateException.class, () ->
                employeeService.editDraftRequest(55L, validRequestDto(2000, start, beforeStart, "DRAFT"), "owner@test.com"));
        verify(travelRequestRepository, never()).save(any());
    }

    @Test
    void directSubmittedCreateAndEditRouteThroughPolicyValidation() {
        TravelPolicy policy = new TravelPolicy();
        policy.setActive(true);
        policy.setMaxBudget(10000.0);

        when(userRepository.findByEmail("owner@test.com")).thenReturn(Optional.of(owner));
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(travelPolicyRepository.findByActiveTrue()).thenReturn(List.of(policy));

        LocalDate start = LocalDate.of(2027, 9, 1);
        LocalDate end = LocalDate.of(2027, 9, 3);

        // Over budget direct SUBMITTED -> POLICY_VALIDATION
        String msg1 = employeeService.createRequest(validRequestDto(25000, start, end, "SUBMITTED"), ownerToken);
        assertEquals("Request submitted — pending policy validation", msg1);

        // Within budget direct SUBMITTED -> MANAGER_REVIEW
        String msg2 = employeeService.createRequest(validRequestDto(8000, start, end, "SUBMITTED"), ownerToken);
        assertEquals("Request submitted for manager approval", msg2);

        org.mockito.ArgumentCaptor<TravelRequest> captor = org.mockito.ArgumentCaptor.forClass(TravelRequest.class);
        verify(travelRequestRepository, times(2)).save(captor.capture());
        assertEquals(RequestStatus.POLICY_VALIDATION, captor.getAllValues().get(0).getStatus());
        assertTrue(captor.getAllValues().get(0).getPolicyViolated());
        assertEquals(RequestStatus.MANAGER_REVIEW, captor.getAllValues().get(1).getStatus());
        assertFalse(captor.getAllValues().get(1).getPolicyViolated());

        // Edit draft directly to SUBMITTED (over budget) -> POLICY_VALIDATION
        TravelRequest draft = new TravelRequest();
        draft.setId(60L);
        draft.setUser(owner);
        draft.setStatus(RequestStatus.DRAFT);
        when(userRepository.findByEmailIgnoreCase("owner@test.com")).thenReturn(Optional.of(owner));
        when(travelRequestRepository.findById(60L)).thenReturn(Optional.of(draft));

        String msg3 = employeeService.editDraftRequest(60L, validRequestDto(15000, start, end, "SUBMITTED"), "owner@test.com");
        assertEquals("Request submitted — pending policy validation", msg3);
        assertEquals(RequestStatus.POLICY_VALIDATION, draft.getStatus());
        assertTrue(draft.getPolicyViolated());
    }

    @Test
    void rejectsNegativeZeroOrNonFiniteExpenseAmount() {
        TravelRequest req = new TravelRequest();
        req.setId(70L);
        req.setUser(owner);
        req.setStatus(RequestStatus.TRAVEL_IN_PROGRESS);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(travelRequestRepository.findById(70L)).thenReturn(Optional.of(req));

        for (double badAmt : new double[] { -100, 0, Double.NaN, Double.POSITIVE_INFINITY }) {
            ExpenseDTO dto = new ExpenseDTO();
            dto.setTravelRequestId(70L);
            dto.setTitle("Bad");
            dto.setAmount(badAmt);
            dto.setCategory(ExpenseCategory.FOOD);
            dto.setExpenseDate(LocalDate.of(2027, 9, 1));
            assertThrows(IllegalStateException.class, () -> expenseService.addExpense(1L, dto, null));
        }

        verify(expenseRepository, never()).save(any());
    }
}
