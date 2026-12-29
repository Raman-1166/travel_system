package com.travel.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.travel.dto.ItineraryDTO;
import com.travel.entity.Itinerary;
import com.travel.service.ItineraryService;

@RestController
@RequestMapping("/api/itinerary")
@CrossOrigin("*")
public class ItineraryController {

    @Autowired
    private ItineraryService itineraryService;

    @PostMapping("/add")
    public String addItinerary(@RequestBody ItineraryDTO dto, Authentication authentication) {
        return itineraryService.addItinerary(dto, authentication.getName());
    }

    @GetMapping("/request/{requestId}")
    public List<Itinerary> getItinerary(@PathVariable Long requestId, Authentication authentication) {
        return itineraryService.getItinerary(requestId, authentication.getName());
    }

    @PutMapping("/start/{requestId}")
    public String startTravel(@PathVariable Long requestId, Authentication authentication) {
        return itineraryService.startTravel(requestId, authentication.getName());
    }

    @PutMapping("/complete/{requestId}")
    public String completeTravel(@PathVariable Long requestId, Authentication authentication) {
        return itineraryService.completeTravel(requestId, authentication.getName());
    }
}