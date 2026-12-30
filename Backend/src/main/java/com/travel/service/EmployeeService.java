package com.travel.service;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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


    private void validateTravelRequestInput(CreateTravelRequestDTO dto) {
        if (dto.getBudget() == null || !Double.isFinite(dto.getBudget()) || dto.getBudget() <= 0) {
            throw new IllegalStateException("Budget must be greater than 0");
        }
        if (dto.getStartDate() != null && dto.getEndDate() != null
                && dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new IllegalStateException("End date cannot be before start date");
        }
    }

    private boolean evaluatePolicyAndRoute(TravelRequest req) {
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
            return true;
        }

        req.setPolicyViolated(false);
        req.setPolicyViolationReason(null);
        req.setStatus(RequestStatus.MANAGER_REVIEW);
        return false;
    }

    public String createRequest(CreateTravelRequestDTO dto, String token) {

        validateTravelRequestInput(dto);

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

        if ("SUBMITTED".equalsIgnoreCase(dto.getStatus())) {
            boolean violated = evaluatePolicyAndRoute(req);
            travelRequestRepository.save(req);
            return violated
                    ? "Request submitted — pending policy validation"
                    : "Request submitted for manager approval";
        }

        req.setStatus(RequestStatus.DRAFT);
        req.setPolicyViolated(false);
        req.setPolicyViolationReason(null);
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

        validateTravelRequestInput(dto);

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

        if ("SUBMITTED".equalsIgnoreCase(dto.getStatus())) {
            boolean violated = evaluatePolicyAndRoute(req);
            travelRequestRepository.save(req);
            return violated
                    ? "Request submitted — pending policy validation"
                    : "Request submitted for manager approval";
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

        if (req.getBudget() == null || !Double.isFinite(req.getBudget()) || req.getBudget() <= 0) {
            throw new IllegalStateException("Budget must be greater than 0");
        }
        if (req.getStartDate() != null && req.getEndDate() != null
                && req.getEndDate().isBefore(req.getStartDate())) {
            throw new IllegalStateException("End date cannot be before start date");
        }

        boolean violated = evaluatePolicyAndRoute(req);

        travelRequestRepository.save(req);

        return violated
                ? "Request submitted — pending policy validation"
                : "Request submitted for manager approval";
    }


    public String deleteRequest(Long requestId, String token) {

        Long userId = getUserIdFromToken(token);

        TravelRequest req = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (req.getUser() == null || !req.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You can only delete your own travel requests");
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

        if (req.getUser() == null || !req.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You can only start your own travel request");
        }

        req.setStatus(RequestStatus.TRAVEL_IN_PROGRESS);

        travelRequestRepository.save(req);

        return "Travel started";
    }

    public String completeTravel(Long requestId, String token) {

        Long userId = getUserIdFromToken(token);

        TravelRequest req = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if (req.getUser() == null || !req.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You can only complete your own travel request");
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

        if (dto.getName() != null && !dto.getName().isBlank()) {
            user.setName(dto.getName().trim());
        }

        if (dto.getEmail() != null && !dto.getEmail().isBlank()) {
            String normalizedEmail = dto.getEmail().trim().toLowerCase(Locale.ROOT);
            if (!normalizedEmail.equalsIgnoreCase(user.getEmail())
                    && userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
                throw new IllegalStateException("Email already exists");
            }
            user.setEmail(normalizedEmail);
        }

        String currentPassword = dto.getCurrentPassword() != null ? dto.getCurrentPassword().trim() : null;
        String requestedNewPassword = (dto.getNewPassword() != null && !dto.getNewPassword().isBlank())
                ? dto.getNewPassword().trim()
                : (dto.getPassword() != null && !dto.getPassword().isBlank() ? dto.getPassword().trim() : null);

        boolean wantsPasswordChange = (currentPassword != null && !currentPassword.isEmpty())
                || requestedNewPassword != null;

        if (wantsPasswordChange) {
            if (currentPassword == null || currentPassword.isEmpty()) {
                throw new IllegalStateException("Current password is required");
            }
            if (requestedNewPassword == null) {
                throw new IllegalStateException("New password is required");
            }
            if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
                throw new IllegalStateException("Current password is incorrect");
            }
            if (requestedNewPassword.length() < 8) {
                throw new IllegalStateException("New password must be at least 8 characters");
            }
            user.setPassword(passwordEncoder.encode(requestedNewPassword));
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
