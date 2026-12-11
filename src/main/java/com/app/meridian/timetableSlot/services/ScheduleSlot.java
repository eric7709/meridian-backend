package com.app.meridian.timetableSlot.services;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.teachingAssignment.TeachingAssignment;
import com.app.meridian.term.Term;
import com.app.meridian.timetableSlot.TimetableSlot;
import com.app.meridian.cache.CacheNames;
import com.app.meridian.timetableSlot.TimetableSlotEvents;
import com.app.meridian.timetableSlot.TimetableSlotRepository;
import com.app.meridian.timetableSlot.dto.SlotAvailabilityResponseDTO;
import com.app.meridian.timetableSlot.dto.SlotRequestDTO;
import com.app.meridian.timetableSlot.dto.TeacherConflictDTO;
import java.util.ArrayList;
import java.util.List;
import com.app.meridian.timetableSlot.utils.TimetableSlotMapper;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Schedules a lesson, refusing clashes for the same teacher, class or room. */
@Service
@RequiredArgsConstructor
public class ScheduleSlot {

    private final EntityResolver entityResolver;
    private final TimetableSlotRepository timetableSlotRepository;
    private final TimetableSlotEvents timetableSlotEvents;
    private final TimetableSlotMapper timetableSlotMapper;

    @Transactional
    @CacheEvict(cacheNames = CacheNames.CLASS_TIMETABLE, allEntries = true)
    public TimetableSlot create(SlotRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonNull(request.assignmentId(), "Teaching assignment");
        ValidationUtils.requireNonNull(request.termId(), "Term");
        ValidationUtils.requireNonNull(request.dayOfWeek(), "Day of week");
        ValidationUtils.requireNonNull(request.startTime(), "Start time");
        ValidationUtils.requireNonNull(request.endTime(), "End time");
        if (!request.startTime().isBefore(request.endTime())) {
            throw new BadRequestException("Start time must be before end time");
        }
        TeachingAssignment assignment = entityResolver.resolveTeachingAssignment(request.assignmentId());
        Term term = entityResolver.resolveTerm(request.termId());
        ensureNoClash(request, term.getId(), null, assignment);
        TimetableSlot slot = new TimetableSlot();
        slot.setAssignment(assignment);
        slot.setTerm(term);
        slot.setDayOfWeek(request.dayOfWeek());
        slot.setStartTime(request.startTime());
        slot.setEndTime(request.endTime());
        slot.setRoom(ValidationUtils.trimOrNull(request.room()));
        TimetableSlot saved = timetableSlotRepository.save(slot);
        timetableSlotEvents.broadcastCreated(timetableSlotMapper.toResponse(saved));
        return saved;
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.CLASS_TIMETABLE, allEntries = true)
    public TimetableSlot update(Long id, SlotRequestDTO request) {
        ValidationUtils.requireNonNull(id, "Timetable slot ID");
        TimetableSlot slot = timetableSlotRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Timetable slot not found"));
        TeachingAssignment assignment = request.assignmentId() == null
                ? slot.getAssignment()
                : entityResolver.resolveTeachingAssignment(request.assignmentId());
        Term term = request.termId() == null ? slot.getTerm() : entityResolver.resolveTerm(request.termId());
        var day = request.dayOfWeek() == null ? slot.getDayOfWeek() : request.dayOfWeek();
        var start = request.startTime() == null ? slot.getStartTime() : request.startTime();
        var end = request.endTime() == null ? slot.getEndTime() : request.endTime();
        if (!start.isBefore(end)) {
            throw new BadRequestException("Start time must be before end time");
        }
        ensureNoClash(new SlotRequestDTO(assignment.getId(), term.getId(), day, start, end,
                request.room() == null ? slot.getRoom() : request.room(), request.replaceConflict()), term.getId(), id, assignment);
        slot.setAssignment(assignment);
        slot.setTerm(term);
        slot.setDayOfWeek(day);
        slot.setStartTime(start);
        slot.setEndTime(end);
        if (request.room() != null) {
            slot.setRoom(ValidationUtils.trimOrNull(request.room()));
        }
        TimetableSlot saved = timetableSlotRepository.save(slot);
        timetableSlotEvents.broadcastUpdated(timetableSlotMapper.toResponse(saved));
        return saved;
    }

    @Transactional(readOnly = true)
    public SlotAvailabilityResponseDTO checkAvailability(SlotRequestDTO request, Long excludeSlotId) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonNull(request.assignmentId(), "Teaching assignment");
        ValidationUtils.requireNonNull(request.termId(), "Term");
        ValidationUtils.requireNonNull(request.dayOfWeek(), "Day of week");
        ValidationUtils.requireNonNull(request.startTime(), "Start time");
        ValidationUtils.requireNonNull(request.endTime(), "End time");
        if (!request.startTime().isBefore(request.endTime())) {
            throw new BadRequestException("Start time must be before end time");
        }
        TeachingAssignment assignment = entityResolver.resolveTeachingAssignment(request.assignmentId());
        Clashes clashes = findClashes(request, request.termId(), excludeSlotId, assignment);
        return new SlotAvailabilityResponseDTO(clashes.blockedReason() == null, clashes.blockedReason(),
                clashes.teacherSlots().stream().map(this::toConflict).toList());
    }

    /**
     * A class or room that is already taken is refused outright. A teacher who is already teaching
     * elsewhere is not: with {@code replaceConflict} set, their other lesson(s) at that time are
     * removed and this one is created; without it the request fails and names the class.
     */
    private void ensureNoClash(SlotRequestDTO request, Long termId, Long ignoreSlotId, TeachingAssignment assignment) {
        Clashes clashes = findClashes(request, termId, ignoreSlotId, assignment);
        if (clashes.blockedReason() != null) {
            throw new ConflictException(clashes.blockedReason());
        }
        if (clashes.teacherSlots().isEmpty()) {
            return;
        }
        if (!Boolean.TRUE.equals(request.replaceConflict())) {
            throw new ConflictException(describe(clashes.teacherSlots())
                    + " Confirm to replace it with this lesson.");
        }
        for (TimetableSlot old : clashes.teacherSlots()) {
            timetableSlotRepository.delete(old);
            timetableSlotEvents.broadcastDeleted(old.getId());
        }
        timetableSlotRepository.flush();
    }

    private String describe(List<TimetableSlot> slots) {
        return slots.stream().map(slot -> slot.getAssignment().getTeacher().getUser().getFullName()
                + " is already teaching " + slot.getAssignment().getSubject().getName() + " in "
                + slot.getAssignment().getClassRoom().getName() + " on " + slot.getDayOfWeek() + " from "
                + slot.getStartTime() + " to " + slot.getEndTime() + ".")
                .collect(java.util.stream.Collectors.joining(" "));
    }

    private TeacherConflictDTO toConflict(TimetableSlot slot) {
        TeachingAssignment a = slot.getAssignment();
        return new TeacherConflictDTO(slot.getId(), a.getTeacher().getUser().getFullName(),
                a.getClassRoom().getName(), a.getSubject().getName(), slot.getDayOfWeek().name(),
                slot.getStartTime(), slot.getEndTime());
    }

    private record Clashes(String blockedReason, List<TimetableSlot> teacherSlots) {
    }

    private Clashes findClashes(SlotRequestDTO request, Long termId, Long ignoreSlotId, TeachingAssignment assignment) {
        String blocked = null;
        List<TimetableSlot> teacherSlots = new ArrayList<>();
        for (TimetableSlot existing : timetableSlotRepository.findByTermIdOrderByStartTimeAsc(termId)) {
            if (existing.getId().equals(ignoreSlotId) || existing.getDayOfWeek() != request.dayOfWeek()) {
                continue;
            }
            boolean overlaps = request.startTime().isBefore(existing.getEndTime())
                    && request.endTime().isAfter(existing.getStartTime());
            if (!overlaps) {
                continue;
            }
            TeachingAssignment other = existing.getAssignment();
            if (other.getClassRoom().getId().equals(assignment.getClassRoom().getId())) {
                blocked = "This class already has a lesson at that time. Edit or delete it first.";
            } else if (other.getTeacher().getId().equals(assignment.getTeacher().getId())) {
                teacherSlots.add(existing);
            } else if (blocked == null && request.room() != null && request.room().equalsIgnoreCase(existing.getRoom())) {
                blocked = existing.getRoom() + " is already booked at that time";
            }
        }
        return new Clashes(blocked, teacherSlots);
    }
}
