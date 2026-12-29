package com.travel;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.io.IOException;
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

import com.travel.dto.ExpenseDTO;
import com.travel.entity.Expense;
import com.travel.entity.TravelRequest;
import com.travel.entity.User;
import com.travel.enums.ExpenseCategory;
import com.travel.enums.ExpenseStatus;
import com.travel.enums.RequestStatus;
import com.travel.enums.Role;
import com.travel.repository.ExpenseRepository;
import com.travel.repository.TravelRequestRepository;
import com.travel.repository.UserRepository;
import com.travel.service.ExpenseService;
import com.travel.service.FinanceService;
import com.travel.service.ItineraryService;

@ExtendWith(MockitoExtension.class)
class ExpenseFlowTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TravelRequestRepository travelRequestRepository;

    @InjectMocks
    private ExpenseService expenseService;

    private User owner;
    private User otherUser;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setEmail("owner@test.com");
        owner.setRole(Role.EMPLOYEE);
        owner.setActive(true);

        otherUser = new User();
        otherUser.setId(2L);
        otherUser.setEmail("other@test.com");
        otherUser.setRole(Role.EMPLOYEE);
        otherUser.setActive(true);
    }

    private TravelRequest makeRequest(Long id, RequestStatus status, boolean reimbursed) {
        TravelRequest req = new TravelRequest();
        req.setId(id);
        req.setUser(owner);
        req.setStatus(status);
        req.setReimbursed(reimbursed);
        return req;
    }

    private ExpenseDTO dto(Long requestId, ExpenseCategory category, double amount) {
        ExpenseDTO d = new ExpenseDTO();
        d.setTravelRequestId(requestId);
        d.setTitle("Item " + category);
        d.setAmount(amount);
        d.setCategory(category);
        d.setDescription("desc");
        d.setExpenseDate(LocalDate.of(2027, 4, 1));
        return d;
    }

    @Test
    void allowsTwoExpensesOnSameInProgressTripWithoutOverwritingStatus() throws IOException {
        TravelRequest req = makeRequest(10L, RequestStatus.TRAVEL_IN_PROGRESS, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(travelRequestRepository.findById(10L)).thenReturn(Optional.of(req));

        assertEquals("Expense added successfully", expenseService.addExpense(1L, dto(10L, ExpenseCategory.FOOD, 300), null));
        assertEquals(RequestStatus.TRAVEL_IN_PROGRESS, req.getStatus());
        assertTrue(req.getExpenseSubmitted());
        assertFalse(req.getReimbursed());

        assertEquals("Expense added successfully", expenseService.addExpense(1L, dto(10L, ExpenseCategory.STAY, 1200), null));
        assertEquals(RequestStatus.TRAVEL_IN_PROGRESS, req.getStatus());
        verify(expenseRepository, times(2)).save(any(Expense.class));
    }

    @Test
    void allowsExpensesOnCompletedAndLegacyExpenseSubmittedTripsAndResetsReimbursed() throws IOException {
        TravelRequest completed = makeRequest(11L, RequestStatus.COMPLETED, true);
        TravelRequest legacy = makeRequest(12L, RequestStatus.EXPENSE_SUBMITTED, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(travelRequestRepository.findById(11L)).thenReturn(Optional.of(completed));
        when(travelRequestRepository.findById(12L)).thenReturn(Optional.of(legacy));

        expenseService.addExpense(1L, dto(11L, ExpenseCategory.TRANSPORT, 400), null);
        assertEquals(RequestStatus.COMPLETED, completed.getStatus());
        assertFalse(completed.getReimbursed());

        expenseService.addExpense(1L, dto(12L, ExpenseCategory.MISCELLANEOUS, 150), null);
        assertEquals(RequestStatus.EXPENSE_SUBMITTED, legacy.getStatus());
        assertFalse(legacy.getReimbursed());
    }

    @Test
    void rejectsExpenseForOtherUserOrDisallowedStatus() {
        TravelRequest draft = makeRequest(13L, RequestStatus.DRAFT, false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(userRepository.findById(2L)).thenReturn(Optional.of(otherUser));
        when(travelRequestRepository.findById(13L)).thenReturn(Optional.of(draft));

        assertThrows(AccessDeniedException.class, () ->
                expenseService.addExpense(2L, dto(13L, ExpenseCategory.FOOD, 100), null));
        assertThrows(IllegalStateException.class, () ->
                expenseService.addExpense(1L, dto(13L, ExpenseCategory.FOOD, 100), null));
    }

    @Test
    void deleteExpenseRecalculatesReimbursedAndExpenseSubmittedFlags() {
        TravelRequest completed = makeRequest(14L, RequestStatus.COMPLETED, false);
        Expense reimbursed = new Expense();
        reimbursed.setId(100L);
        reimbursed.setUser(owner);
        reimbursed.setTravelRequest(completed);
        reimbursed.setStatus(ExpenseStatus.REIMBURSED);

        Expense pending = new Expense();
        pending.setId(101L);
        pending.setUser(owner);
        pending.setTravelRequest(completed);
        pending.setStatus(ExpenseStatus.SUBMITTED);

        when(expenseRepository.findById(101L)).thenReturn(Optional.of(pending));
        when(expenseRepository.findByTravelRequest(completed)).thenReturn(List.of(reimbursed, pending));

        expenseService.deleteExpense(101L, 1L);

        verify(expenseRepository).delete(pending);
        assertTrue(completed.getExpenseSubmitted());
        assertTrue(completed.getReimbursed());
        assertEquals(RequestStatus.REIMBURSED, completed.getStatus());
    }

    @Test
    void reimbursementAndCompletionRulesHandlePartialFullUnfinishedAndRejected() {
        org.springframework.test.util.ReflectionTestUtils.setField(expenseService, "expenseRepository", expenseRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(expenseService, "travelRequestRepository", travelRequestRepository);

        FinanceService financeService = new FinanceService();
        org.springframework.test.util.ReflectionTestUtils.setField(financeService, "expenseRepository", expenseRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(financeService, "travelRequestRepository", travelRequestRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(financeService, "expenseService", expenseService);

        ItineraryService itineraryService = new ItineraryService();
        org.springframework.test.util.ReflectionTestUtils.setField(itineraryService, "travelRequestRepository", travelRequestRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(itineraryService, "userRepository", userRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(itineraryService, "expenseService", expenseService);

        // 1. Unfinished trip with 2 expenses: partial -> reimbursed=false; full -> reimbursed=true, status stays TRAVEL_IN_PROGRESS
        TravelRequest unfinished = makeRequest(20L, RequestStatus.TRAVEL_IN_PROGRESS, false);
        Expense e1 = new Expense(); e1.setId(201L); e1.setTravelRequest(unfinished); e1.setStatus(ExpenseStatus.FINANCE_APPROVED);
        Expense e2 = new Expense(); e2.setId(202L); e2.setTravelRequest(unfinished); e2.setStatus(ExpenseStatus.FINANCE_APPROVED);

        when(expenseRepository.findById(201L)).thenReturn(Optional.of(e1));
        when(expenseRepository.findById(202L)).thenReturn(Optional.of(e2));
        when(expenseRepository.findByTravelRequest(unfinished)).thenReturn(List.of(e1, e2));

        financeService.reimburseExpense(201L);
        assertFalse(unfinished.getReimbursed());
        assertEquals(RequestStatus.TRAVEL_IN_PROGRESS, unfinished.getStatus());

        financeService.reimburseExpense(202L);
        assertTrue(unfinished.getReimbursed());
        assertEquals(RequestStatus.TRAVEL_IN_PROGRESS, unfinished.getStatus());

        // Completing that trip promotes it to REIMBURSED
        when(userRepository.findByEmailIgnoreCase("owner@test.com")).thenReturn(Optional.of(owner));
        when(travelRequestRepository.findById(20L)).thenReturn(Optional.of(unfinished));
        assertEquals("Travel completed successfully", itineraryService.completeTravel(20L, "owner@test.com"));
        assertEquals(RequestStatus.REIMBURSED, unfinished.getStatus());
        assertTrue(unfinished.getReimbursed());

        // 2. Legacy EXPENSE_SUBMITTED trip with 1 reimbursed + 1 pending: complete -> COMPLETED (reimbursed=false), reject pending -> REIMBURSED
        TravelRequest legacy = makeRequest(21L, RequestStatus.EXPENSE_SUBMITTED, false);
        Expense l1 = new Expense(); l1.setId(211L); l1.setTravelRequest(legacy); l1.setStatus(ExpenseStatus.REIMBURSED);
        Expense l2 = new Expense(); l2.setId(212L); l2.setTravelRequest(legacy); l2.setStatus(ExpenseStatus.SUBMITTED);
        when(travelRequestRepository.findById(21L)).thenReturn(Optional.of(legacy));
        when(expenseRepository.findById(212L)).thenReturn(Optional.of(l2));
        when(expenseRepository.findByTravelRequest(legacy)).thenReturn(List.of(l1, l2));

        itineraryService.completeTravel(21L, "owner@test.com");
        assertEquals(RequestStatus.COMPLETED, legacy.getStatus());
        assertFalse(legacy.getReimbursed());

        financeService.rejectExpense(212L);
        assertTrue(legacy.getReimbursed());
        assertEquals(RequestStatus.REIMBURSED, legacy.getStatus());

        // 3. Trip with 0 non-rejected expenses stays COMPLETED with reimbursed=false
        TravelRequest noExp = makeRequest(22L, RequestStatus.TRAVEL_IN_PROGRESS, false);
        when(travelRequestRepository.findById(22L)).thenReturn(Optional.of(noExp));
        when(expenseRepository.findByTravelRequest(noExp)).thenReturn(List.of());
        itineraryService.completeTravel(22L, "owner@test.com");
        assertEquals(RequestStatus.COMPLETED, noExp.getStatus());
        assertFalse(noExp.getReimbursed());
    }
}
