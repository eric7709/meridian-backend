package com.app.meridian.timetableSlot.services;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.cache.CacheNames;
import com.app.meridian.timetableSlot.TimetableSlotEvents;
import com.app.meridian.timetableSlot.TimetableSlotRepository;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.timetableSlot.TimetableSlot;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DeleteTimetableSlot {

    private final TimetableSlotRepository timetableSlotRepository;
    private final TimetableSlotEvents timetableSlotEvents;

    @Transactional
    @CacheEvict(cacheNames = CacheNames.CLASS_TIMETABLE, allEntries = true)
    public void delete(Long id) {
        ValidationUtils.requireNonNull(id, "Timetable slot ID");
        TimetableSlot slot = timetableSlotRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Timetable slot not found"));
        if (slot.getTerm() == null || slot.getTerm().getSession() == null
                || !Boolean.TRUE.equals(slot.getTerm().getSession().getIsCurrent())) {
            throw new BadRequestException("Only the current academic session timetable can be edited.");
        }
        timetableSlotRepository.delete(slot);
        timetableSlotEvents.broadcastDeleted(id);
    }
}
