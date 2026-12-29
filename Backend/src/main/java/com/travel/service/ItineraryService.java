package com.travel.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import com.travel.dto.ItineraryDTO;
import com.travel.entity.Itinerary;
import com.travel.entity.TravelRequest;
import com.travel.entity.User;
import com.travel.enums.RequestStatus;
import com.travel.enums.Role;
import com.travel.repository.ItineraryRepository;
import com.travel.repository.TravelRequestRepository;
import com.travel.repository.UserRepository;

@Service
public class ItineraryService {

    @Autowired
    private ItineraryRepository itineraryRepository;

    @Autowired
    private TravelRequestRepository travelRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ExpenseService expenseService;

    private User getCurrentUser(String userEmail) {
        return userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new AccessDeniedException("User not found"));
    }

    private boolean isOwner(TravelRequest request, User currentUser) {
        return request.getUser() != null && request.getUser().getId().equals(currentUser.getId());
    }

    private void requireOwner(TravelRequest request, User currentUser, String message) {
        if (!isOwner(request, currentUser)) {
            throw new AccessDeniedException(message);
        }
    }

    public String addItinerary(ItineraryDTO dto, String userEmail) {

        User currentUser = getCurrentUser(userEmail);

        TravelRequest request = travelRequestRepository.findById(dto.getTravelRequestId())
                .orElseThrow(() -> new RuntimeException("Travel request not found"));

        requireOwner(request, currentUser, "You can only add itineraries to your own travel requests");

        if (request.getStatus() != RequestStatus.FINANCE_APPROVED) {
            return "Itinerary allowed only after Finance Approval";
        }

        Itinerary itinerary = new Itinerary();

        itinerary.setDayNumber(dto.getDayNumber());
        itinerary.setLocation(dto.getLocation());
        itinerary.setActivity(dto.getActivity());
        itinerary.setHotelName(dto.getHotelName());
        itinerary.setNotes(dto.getNotes());
        itinerary.setTravelRequest(request);

        itineraryRepository.save(itinerary);

        request.setStatus(RequestStatus.ITINERARY_CREATED);
        travelRequestRepository.save(request);

        return "Itinerary created successfully";
    }


    public List<Itinerary> getItinerary(Long requestId, String userEmail) {

        User currentUser = getCurrentUser(userEmail);

        TravelRequest request = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        Role role = currentUser.getRole();
        boolean canViewAll = role == Role.MANAGER || role == Role.FINANCE || role == Role.ADMIN;

        if (!isOwner(request, currentUser) && !canViewAll) {
            throw new AccessDeniedException("You do not have permission to view this itinerary");
        }

        return itineraryRepository.findByTravelRequestOrderByDayNumberAsc(request);
    }


    public String startTravel(Long requestId, String userEmail) {

        User currentUser = getCurrentUser(userEmail);

        TravelRequest request = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        requireOwner(request, currentUser, "You can only start your own travel request");

        if (request.getStatus() != RequestStatus.ITINERARY_CREATED) {
            return "Travel cannot start before itinerary creation";
        }

        request.setStatus(RequestStatus.TRAVEL_IN_PROGRESS);
        travelRequestRepository.save(request);

        return "Travel started successfully";
    }

   
    public String completeTravel(Long requestId, String userEmail) {

        User currentUser = getCurrentUser(userEmail);

        TravelRequest request = travelRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        requireOwner(request, currentUser, "You can only complete your own travel request");

        if (request.getStatus() != RequestStatus.TRAVEL_IN_PROGRESS
                && request.getStatus() != RequestStatus.EXPENSE_SUBMITTED) {
            throw new IllegalStateException("Travel is not in progress");
        }

        request.setStatus(RequestStatus.COMPLETED);
        expenseService.recalculateTripExpenseStatus(request);

        return "Travel completed successfully";
    }
}
