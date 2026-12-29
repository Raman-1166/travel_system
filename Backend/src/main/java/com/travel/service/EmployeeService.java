package com.travel.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.travel.dto.*;
import com.travel.entity.*;
import com.travel.enums.*;
import com.travel.repository.*;
import com.travel.util.JwtUtil;

@Service
public class EmployeeService {

    @Autowired
    private TravelRequestRepository travelRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private com.travel.repository.TravelPolicyRepository travelPolicyRepository;

    @Autowired
    private ItineraryRepository itineraryRepository;

    public Long getUserIdFromToken(String token) {

        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        String email = JwtUtil.extractEmail(token);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return user.getId();
    }


    public String createRequest(CreateTravelRequestDTO dto, String token) {

        Long userId = getUserIdFromToken(token);

        User user = userRepository.findById(userId).orElseThrow();

        TravelRequest req = new TravelRequest();

        req.setUser(user);
        req.setSource(dto.getSource());
        req.setDestination(dto.getDestination());
        req.setPurpose(dto.getPurpose());
        req.setStartDate(dto.getStartDate());
        req.setEndDate(dto.getEndDate());
        req.setBudget(dto.getBudget());
        req.setTransportMode(dto.getTransportMode());
        req.setAccommodation(dto.getAccommodation());
        req.setDescription(dto.getDescription());
        req.setDocumentUrl(dto.getDocumentUrl());


        List<com.travel.entity.TravelPolicy> policies = travelPolicyRepository.findByActiveTrue();
        StringBuilder violations = new StringBuilder();

        for (com.travel.entity.TravelPolicy policy : policies) {
            if (dto.getBudget() != null && policy.getMaxBudget() != null
                    && dto.getBudget() > policy.getMaxBudget()) {
                violations.append("Budget ₹").append(dto.getBudget())
                        .append(" exceeds policy limit of ₹").append(policy.getMaxBudget()).append(". ");
            }
        }

        if (violations.length() > 0) {
            req.setPolicyViolated(true);
            req.setPolicyViolationReason(violations.toString().trim());
        } else {
            req.setPolicyViolated(false);
        }

        if ("SUBMITTED".equals(dto.getStatus())) {
            req.setStatus(RequestStatus.SUBMITTED);
        } else {
            req.setStatus(RequestStatus.DRAFT);
        }

        travelRequestRepository.save(req);

        return "Travel request created successfully";
    }

    public List<TravelRequestResponse> getMyRequests(String token) {

        Long userId = getUserIdFromToken(token);

        User user = userRepository.findById(userId).orElseThrow();

        return travelRequestRepository.findByUser(user)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private TravelRequestResponse mapToResponse(TravelRequest req) {

        TravelRequestResponse res = new TravelRequestResponse();

        res.setId(req.getId());
        res.setSource(req.getSource());
        res.setDestination(req.getDestination());
        res.setPurpose(req.getPurpose());
        res.setStartDate(req.getStartDate());
        res.setEndDate(req.getEndDate());
        res.setBudget(req.getBudget());
        res.setDocumentUrl(req.getDocumentUrl());
        res.setPolicyViolated(req.getPolicyViolated());
        res.setPolicyViolationReason(req.getPolicyViolationReason());
        res.setStatus(req.getStatus());
        res.setTransportMode(req.getTransportMode());
        res.setAccommodation(req.getAccommodation());
        res.setDescription(req.getDescription());
        res.setManagerComment(req.getManagerComment());
        res.setFinanceComment(req.getFinanceComment());
        res.setEmployeeName(req.getUser().getName());
        res.setCreatedAt(req.getCreatedAt());

        Double actual = expenseRepository.findByTravelRequest(req)
                .stream()
                .mapToDouble(com.travel.entity.Expense::getAmount)
                .sum();
        res.setActualExpense(actual);

        return res;
    }

    public String editDraftRequest(Long requestId, CreateTravelRequestDTO dto, String userEmail) {

        User user = userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new AccessDeniedException("User not found"));

        TravelRequest req = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (req.getUser() == null || !req.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only edit your own travel requests");
        }

        if (req.getStatus() != RequestStatus.DRAFT) {
            return "Only draft can be edited";
        }

        req.setSource(dto.getSource());
        req.setDestination(dto.getDestination());
        req.setPurpose(dto.getPurpose());
        req.setStartDate(dto.getStartDate());
        req.setEndDate(dto.getEndDate());
        req.setBudget(dto.getBudget());
        req.setTransportMode(dto.getTransportMode());
        req.setAccommodation(dto.getAccommodation());
        req.setDescription(dto.getDescription());
        req.setDocumentUrl(dto.getDocumentUrl());

        if ("SUBMITTED".equals(dto.getStatus())) {
            req.setStatus(RequestStatus.SUBMITTED);
        }

        travelRequestRepository.save(req);

        return "Request updated";
    }


    public String submitRequest(Long requestId, String userEmail) {

        User user = userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new AccessDeniedException("User not found"));

        TravelRequest req = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (req.getUser() == null || !req.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only submit your own travel requests");
        }

        if (req.getStatus() != RequestStatus.DRAFT) {
            return "Only draft can be submitted";
        }

        req.setStatus(RequestStatus.SUBMITTED);

        List<com.travel.entity.TravelPolicy> policies = travelPolicyRepository.findByActiveTrue();
        StringBuilder violations = new StringBuilder();

        for (com.travel.entity.TravelPolicy policy : policies) {
            if (req.getBudget() != null && policy.getMaxBudget() != null
                    && req.getBudget() > policy.getMaxBudget()) {
                violations.append("Budget ₹").append(req.getBudget())
                        .append(" exceeds policy limit of ₹").append(policy.getMaxBudget()).append(". ");
            }
        }

        if (violations.length() > 0) {
            req.setPolicyViolated(true);
            req.setPolicyViolationReason(violations.toString().trim());
            req.setStatus(RequestStatus.POLICY_VALIDATION);
        } else {
            req.setPolicyViolated(false);
            req.setPolicyViolationReason(null);
            req.setStatus(RequestStatus.MANAGER_REVIEW);
        }

        travelRequestRepository.save(req);

        return violations.length() > 0
                ? "Request submitted — pending policy validation"
                : "Request submitted for manager approval";
    }


    public String deleteRequest(Long requestId, String token) {

        Long userId = getUserIdFromToken(token);

        TravelRequest req = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (!req.getUser().getId().equals(userId)) {
            return "Unauthorized";
        }

        List<Itinerary> itineraries = itineraryRepository.findByTravelRequestOrderByDayNumberAsc(req);
        if (itineraries != null && !itineraries.isEmpty()) {
            itineraryRepository.deleteAll(itineraries);
        }

        List<Expense> expenses = expenseRepository.findByTravelRequest(req);
        if (expenses != null && !expenses.isEmpty()) {
            expenseRepository.deleteAll(expenses);
        }

        travelRequestRepository.delete(req);

        return "Request deleted";
    }


    public String startTravel(Long requestId, String token) {

        Long userId = getUserIdFromToken(token);

        TravelRequest req = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (!req.getUser().getId().equals(userId)) {
            return "Unauthorized";
        }

        req.setStatus(RequestStatus.TRAVEL_IN_PROGRESS);

        travelRequestRepository.save(req);

        return "Travel started";
    }

    public String completeTravel(Long requestId, String token) {

        Long userId = getUserIdFromToken(token);

        TravelRequest req = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (!req.getUser().getId().equals(userId)) {
            return "Unauthorized";
        }

        req.setStatus(RequestStatus.COMPLETED);

        travelRequestRepository.save(req);

        return "Travel completed";
    }


    public ProfileResponse getProfile(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        ProfileResponse res = new ProfileResponse();

        res.setName(user.getName());
        res.setEmail(user.getEmail());
        res.setRole(user.getRole() != null ? user.getRole().name() : null);
        res.setDepartment(user.getDepartment());

        return res;
    }


    public String updateProfile(Long userId, ProfileUpdateDTO dto) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (dto.getName() != null) user.setName(dto.getName());
        if (dto.getEmail() != null) user.setEmail(dto.getEmail());

        if (dto.getPassword() != null) {
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
        }

        userRepository.save(user);

        return "Profile updated";
    }


    public Map<String, Object> getDashboard(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<TravelRequest> requests = travelRequestRepository.findByUser(user);

        long total = requests.size();
        long pending = requests.stream()
                .filter(r -> r.getStatus() == RequestStatus.SUBMITTED || r.getStatus() == RequestStatus.DRAFT)
                .count();
        long approved = requests.stream()
                .filter(r -> r.getStatus() == RequestStatus.MANAGER_APPROVED || r.getStatus() == RequestStatus.FINANCE_APPROVED)
                .count();
        long rejected = requests.stream()
                .filter(r -> r.getStatus() == RequestStatus.REJECTED)
                .count();
        double totalBudget = requests.stream().mapToDouble(TravelRequest::getBudget).sum();

        List<TravelRequestResponse> upcomingTrips = requests.stream()
                .filter(r -> (r.getStatus() == RequestStatus.MANAGER_APPROVED || r.getStatus() == RequestStatus.FINANCE_APPROVED)
                        && !r.getStartDate().isBefore(java.time.LocalDate.now()))
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        Map<String, Object> dashboard = new HashMap<>();
        dashboard.put("totalRequests", total);
        dashboard.put("pendingRequests", pending);
        dashboard.put("approvedRequests", approved);
        dashboard.put("rejectedRequests", rejected);
        dashboard.put("totalBudget", totalBudget);
        dashboard.put("upcomingTrips", upcomingTrips);

        return dashboard;
    }
}
