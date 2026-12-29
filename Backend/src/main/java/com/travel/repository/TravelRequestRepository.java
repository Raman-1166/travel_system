package com.travel.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.travel.entity.TravelRequest;
import com.travel.entity.User;
import com.travel.enums.RequestStatus;

public interface TravelRequestRepository
        extends JpaRepository<TravelRequest, Long> {

    List<TravelRequest> findByUser(
            User user
    );

    List<TravelRequest> findByStatus(
            RequestStatus status
    );

    List<TravelRequest> findByPolicyViolatedTrue();

}
