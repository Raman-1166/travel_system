package com.travel.service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.travel.dto.ExpenseResponse;
import com.travel.dto.TravelRequestResponse;
import com.travel.entity.*;
import com.travel.enums.*;
import com.travel.repository.*;

@Service
public class FinanceService {

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private TravelRequestRepository travelRequestRepository;

    @Autowired
    private ExpenseService expenseService;


    public String approveExpense(Long expenseId) {

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("Expense not found"));

        expense.setStatus(ExpenseStatus.FINANCE_APPROVED);
        expense.setFinanceComment("Approved by Finance");
        expense.setActionDate(LocalDateTime.now());

        expenseRepository.save(expense);

        return "Expense approved successfully";
    }


    public String rejectExpense(Long expenseId) {

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("Expense not found"));

        expense.setStatus(ExpenseStatus.REJECTED);
        expense.setFinanceComment("Rejected by Finance");
        expense.setActionDate(LocalDateTime.now());

        expenseRepository.save(expense);
        expenseService.recalculateTripExpenseStatus(expense.getTravelRequest());

        return "Expense rejected successfully";
    }


    public String reimburseExpense(Long expenseId) {

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new RuntimeException("Expense not found"));

        expense.setStatus(ExpenseStatus.REIMBURSED);
        expense.setFinanceComment("Payment completed");
        expense.setActionDate(LocalDateTime.now());

        expenseRepository.save(expense);
        expenseService.recalculateTripExpenseStatus(expense.getTravelRequest());

        return "Expense reimbursed successfully";
    }

    public List<ExpenseResponse> getPendingApprovals() {

        List<Expense> expenses =
                expenseRepository.findByStatus(ExpenseStatus.FINANCE_REVIEW);

        return expenses.stream().map(e -> {

            ExpenseResponse dto = new ExpenseResponse();

            dto.setId(e.getId());
            dto.setTitle(e.getTitle());
            dto.setAmount(e.getAmount());
            dto.setCategory(e.getCategory());
            dto.setDescription(e.getDescription());
            dto.setEmployeeName(e.getUser().getName());
            dto.setStatus(e.getStatus());
            dto.setExpenseDate(e.getExpenseDate());
            dto.setFinanceComment(e.getFinanceComment());
            dto.setActionDate(e.getActionDate());
            if (e.getTravelRequest() != null) {
                dto.setTravelRequestId(e.getTravelRequest().getId());
            }
            dto.setReceiptUrl(ExpenseService.toReceiptApiUrl(e));

            return dto;

        }).collect(Collectors.toList());
    }


    public List<ExpenseResponse> getPendingReimbursements() {

        List<Expense> expenses =
                expenseRepository.findByStatus(ExpenseStatus.SUBMITTED);

        return expenses.stream().map(e -> {

            ExpenseResponse dto = new ExpenseResponse();

            dto.setId(e.getId());
            dto.setTitle(e.getTitle());
            dto.setAmount(e.getAmount());
            dto.setCategory(e.getCategory());
            dto.setDescription(e.getDescription());
            dto.setEmployeeName(e.getUser().getName());
            dto.setStatus(e.getStatus());
            dto.setExpenseDate(e.getExpenseDate());
            dto.setFinanceComment(e.getFinanceComment());
            dto.setActionDate(e.getActionDate());
            if (e.getTravelRequest() != null) {
                dto.setTravelRequestId(e.getTravelRequest().getId());
            }
            dto.setReceiptUrl(ExpenseService.toReceiptApiUrl(e));

            return dto;

        }).collect(Collectors.toList());
    }


    public Map<String, Object> getDashboard() {

        Map<String, Object> map = new HashMap<>();

        map.put("totalExpenses", expenseRepository.count());
        map.put("pending", expenseRepository.countByStatus(ExpenseStatus.FINANCE_REVIEW));
        map.put("approved", expenseRepository.countByStatus(ExpenseStatus.FINANCE_APPROVED));
        map.put("reimbursed", expenseRepository.countByStatus(ExpenseStatus.REIMBURSED));
        map.put("rejected", expenseRepository.countByStatus(ExpenseStatus.REJECTED));

        return map;
    }


    public List<TravelRequestResponse> getFinanceReviewRequests() {

        List<TravelRequest> requests =
                travelRequestRepository.findByStatus(RequestStatus.FINANCE_REVIEW);

        return requests.stream().map(r -> {

            TravelRequestResponse dto = new TravelRequestResponse();

            dto.setId(r.getId());
            dto.setSource(r.getSource());
            dto.setDestination(r.getDestination());
            dto.setPurpose(r.getPurpose());
            dto.setStartDate(r.getStartDate());
            dto.setEndDate(r.getEndDate());
            dto.setBudget(r.getBudget());
            dto.setTransportMode(r.getTransportMode());
            dto.setAccommodation(r.getAccommodation());
            dto.setStatus(r.getStatus());
            dto.setDocumentUrl(r.getDocumentUrl());
            dto.setPolicyViolated(r.getPolicyViolated());
            dto.setPolicyViolationReason(r.getPolicyViolationReason());
            dto.setManagerComment(r.getManagerComment());
            dto.setEmployeeName(r.getUser().getName());
            dto.setDescription(r.getDescription());
            dto.setFinanceComment(r.getFinanceComment());
            dto.setCreatedAt(r.getCreatedAt());
            Double actual = expenseRepository.findByTravelRequest(r).stream().mapToDouble(com.travel.entity.Expense::getAmount).sum();
            dto.setActualExpense(actual);

            return dto;

        }).collect(Collectors.toList());
    }


    public String approveTravelRequest(Long requestId) {

        TravelRequest request = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        request.setStatus(RequestStatus.FINANCE_APPROVED);

        travelRequestRepository.save(request);

        return "Travel request approved by finance";
    }


    public Map<String, Double> getCategoryReport() {

        List<Expense> expenses = expenseRepository.findAll();

        Map<String, Double> map = new HashMap<>();

        for (Expense e : expenses) {

            if (e.getStatus() == ExpenseStatus.REIMBURSED
                    || e.getStatus() == ExpenseStatus.FINANCE_APPROVED) {

                String category = e.getCategory().name();

                map.put(category,
                        map.getOrDefault(category, 0.0) + e.getAmount());
            }
        }

        return map;
    }


    public List<ExpenseResponse> getRecentExpenses() {

        return expenseRepository.findTop10ByOrderByIdDesc()
                .stream().map(e -> {

                    ExpenseResponse dto = new ExpenseResponse();

                    dto.setId(e.getId());
                    dto.setTitle(e.getTitle());
                    dto.setAmount(e.getAmount());
                    dto.setCategory(e.getCategory());
                    dto.setStatus(e.getStatus());
            dto.setEmployeeName(e.getUser().getName());
            dto.setActionDate(e.getActionDate());
            dto.setDescription(e.getDescription());
            dto.setExpenseDate(e.getExpenseDate());
            dto.setFinanceComment(e.getFinanceComment());
            if (e.getTravelRequest() != null) {
                dto.setTravelRequestId(e.getTravelRequest().getId());
            }
            dto.setReceiptUrl(ExpenseService.toReceiptApiUrl(e));

            return dto;

        }).collect(Collectors.toList());
    }


    public Map<String, Double> departmentExpenseReport() {

        List<Expense> expenses = expenseRepository.findAll();

        Map<String, Double> map = new HashMap<>();

        for (Expense e : expenses) {

            if (e.getStatus() == ExpenseStatus.REIMBURSED) {

                String dept = e.getUser().getDepartment();

                map.put(dept,
                        map.getOrDefault(dept, 0.0) + e.getAmount());
            }
        }

        return map;
    }


    public Map<String, Double> getMonthlyExpenseReport() {

        List<Expense> expenses = expenseRepository.findAll();

        Map<String, Double> map = new LinkedHashMap<>();

        for (Expense e : expenses) {

            if (e.getExpenseDate() != null) {

                String month = e.getExpenseDate().getMonth().toString()
                        + " " + e.getExpenseDate().getYear();

                map.put(month,
                        map.getOrDefault(month, 0.0) + e.getAmount());
            }
        }

        return map;
    }

    public Map<String, Long> getMonthlyRequestReport() {

        List<TravelRequest> requests = travelRequestRepository.findAll();

        Map<String, Long> map = new LinkedHashMap<>();

        for (TravelRequest r : requests) {

            if (r.getCreatedAt() != null) {

                String month = r.getCreatedAt().getMonth().toString()
                        + " " + r.getCreatedAt().getYear();

                map.put(month,
                        map.getOrDefault(month, 0L) + 1);
            }
        }

        return map;
    }

    public String rejectTravelRequest(Long requestId, String comment) {

        TravelRequest request = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Travel request not found"));

        request.setStatus(RequestStatus.REJECTED);
        request.setFinanceComment(comment);

        travelRequestRepository.save(request);

        return "Travel request rejected by finance";
    }
    
    public List<ExpenseResponse> getPaymentHistory() {

        List<Expense> expenses = expenseRepository.findAll();

        return expenses.stream()

                .filter(e ->
                        e.getStatus() == ExpenseStatus.REJECTED ||
                        e.getStatus() == ExpenseStatus.FINANCE_APPROVED ||
                        e.getStatus() == ExpenseStatus.REIMBURSED
                )

                .map(e -> {

                    ExpenseResponse dto = new ExpenseResponse();

                    dto.setId(e.getId());
                    dto.setTitle(e.getTitle());
                    dto.setAmount(e.getAmount());
                    dto.setCategory(e.getCategory());
                    dto.setStatus(e.getStatus());
                    dto.setEmployeeName(e.getUser().getName());
            dto.setFinanceComment(e.getFinanceComment());
            dto.setActionDate(e.getActionDate());
            dto.setDescription(e.getDescription());
            dto.setExpenseDate(e.getExpenseDate());
            if (e.getTravelRequest() != null) {
                dto.setTravelRequestId(e.getTravelRequest().getId());
            }
            dto.setReceiptUrl(ExpenseService.toReceiptApiUrl(e));

            return dto;

        }).collect(Collectors.toList());
    }
    
}
