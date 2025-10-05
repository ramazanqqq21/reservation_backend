package com.example.rama.SpringBootRest.reservation;

import com.example.rama.SpringBootRest.reservation.availability.ReservationAvailabilityService;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class ReservationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);
    private final ReservationRepository reservationRepository;
    private final ReservationMapper reservationMapper;
    private final ReservationAvailabilityService reservationAvailabilityService;

    public ReservationService(ReservationRepository reservationRepository, ReservationMapper reservationMapper, ReservationAvailabilityService reservationAvailabilityService) {
        this.reservationRepository = reservationRepository;
        this.reservationMapper = reservationMapper;
        this.reservationAvailabilityService = reservationAvailabilityService;
    }

    public Reservation getReservationById(Long id) {
        ReservationEntity reservationEntity = reservationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Not found reservation by id = " + id));

        return reservationMapper.toDomain(reservationEntity);
    }

    public List<Reservation> searchAllByFilter(
            ReservationSearchFilter filter
    ) {
        int pageSize = filter.pageSize() != null
                ? filter.pageSize() : 10;
        int pageNumber = filter.pageNumber() != null
                ? filter.pageNumber() : 0;
        var pageable = Pageable
                .ofSize(pageSize)
                .withPage(pageNumber);
        List<ReservationEntity> allEntities = reservationRepository.searchAllByFilter(
                filter.roomId(),
                filter.userId(),
                pageable
        );
        log.info("передались данные {}", allEntities);


        return allEntities.stream()
                .map(reservationMapper::toDomain
                ).toList();
    }

    public Reservation createReservation(Reservation reservation) {
        if (reservation.status() != null) {
            throw new IllegalArgumentException("Status should be empty");
        }
        if(!reservation.endDate().isAfter(reservation.startDate())) {
            throw new IllegalArgumentException("End date should be after start date");
        }

        var entityToSave = reservationMapper.toEntity(reservation);
        entityToSave.setStatus(ReservationStatus.PENDING);


        var savedEntity = reservationRepository.save(entityToSave);
        return reservationMapper.toDomain(savedEntity);
    }

    public Reservation updateReservation(Long id, Reservation reservationToUpdate) {

        ReservationEntity reservationEntity = reservationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Not found reservation by id = " + id));

        if (reservationEntity.getStatus() != ReservationStatus.PENDING) {
            throw new IllegalStateException("Cannot update reservation with status " + reservationEntity.getStatus());
        }

        if(!reservationToUpdate.endDate().isAfter(reservationToUpdate.startDate())) {
            throw new IllegalArgumentException("End date should be after start date");
        }

        var reservationToSave = reservationMapper.toEntity(reservationToUpdate);
        reservationToSave.setStatus(reservationEntity.getStatus());
        reservationToSave.setId(reservationEntity.getId());

        var updatedReservation = reservationRepository.save(reservationToSave);
        return reservationMapper.toDomain(updatedReservation);
    }

    @Transactional
    public void cancelReservation(Long id) {
        var reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Not found reservation by id = " + id));

        if(reservation.getStatus().equals(ReservationStatus.APPROVED)) {
            throw new IllegalStateException("Cannot cancel reservation with status " + reservation.getStatus()
            + ".\nContact manager.");
        }

        if(reservation.getStatus().equals(ReservationStatus.CANCELLED)) {
            throw new IllegalStateException("Reservations are already " + reservation.getStatus());
        }
        reservationRepository.setStatus(id, ReservationStatus.CANCELLED);
        log.info("Successfully cancelReservation id={}", id);
    }

    public Reservation approveReservation(Long id) {

        ReservationEntity reservationEntity = reservationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Not found reservation by id = " + id));

        if (reservationEntity.getStatus() != ReservationStatus.PENDING) {
            throw new IllegalStateException("Cannot approve reservation with status " + reservationEntity.getStatus());
        }
        var isAvailableToApprove = reservationAvailabilityService.isReservationAvailable(
                reservationEntity.getRoomId(),
                reservationEntity.getStartDate(),
                reservationEntity.getEndDate()
        );

        if (!isAvailableToApprove) {
            throw new IllegalStateException("Cannot approve reservation because reservation is conflict.");
        }

        reservationEntity.setStatus(ReservationStatus.APPROVED);
        reservationRepository.save(reservationEntity);
        return reservationMapper.toDomain(reservationEntity);
    }



}
