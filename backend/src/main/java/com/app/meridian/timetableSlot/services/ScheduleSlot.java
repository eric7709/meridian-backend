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
import com.app.meridian.timetableSlot.utils.TimetableSlotMapper;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ScheduleSlot {
    private final EntityResolver entityResolver;
    private final TimetableSlotRepository timetableSlotRepository;
    private final TimetableSlotEvents timetableSlotEvents;
    private final TimetableSlotMapper timetableSlotMapper;

    @Transactional @CacheEvict(cacheNames = CacheNames.CLASS_TIMETABLE, allEntries = true)
    public TimetableSlot create(SlotRequestDTO request) {
        validate(request);
        List<TeachingAssignment> assignments = resolveAssignments(request);
        Term term = entityResolver.resolveTerm(request.termId());
        requireCurrentSession(term);
        ensureNoClash(request, term.getId(), null, assignments);
        TimetableSlot slot = new TimetableSlot();
        applyAssignments(slot, assignments);
        slot.setTerm(term); slot.setDayOfWeek(request.dayOfWeek());
        slot.setStartTime(request.startTime()); slot.setEndTime(request.endTime());
        slot.setRoom(ValidationUtils.trimOrNull(request.room()));
        TimetableSlot saved = timetableSlotRepository.save(slot);
        timetableSlotEvents.broadcastCreated(timetableSlotMapper.toResponse(saved));
        return saved;
    }

    @Transactional @CacheEvict(cacheNames = CacheNames.CLASS_TIMETABLE, allEntries = true)
    public TimetableSlot update(Long id, SlotRequestDTO request) {
        ValidationUtils.requireNonNull(id, "Timetable slot ID");
        TimetableSlot slot = timetableSlotRepository.findById(id).orElseThrow(() -> new NotFoundException("Timetable slot not found"));
        requireCurrentSession(slot.getTerm());
        List<TeachingAssignment> assignments = hasAssignments(request) ? resolveAssignments(request) : allAssignments(slot);
        Term term = request.termId() == null ? slot.getTerm() : entityResolver.resolveTerm(request.termId());
        requireCurrentSession(term);
        var day = request.dayOfWeek() == null ? slot.getDayOfWeek() : request.dayOfWeek();
        var start = request.startTime() == null ? slot.getStartTime() : request.startTime();
        var end = request.endTime() == null ? slot.getEndTime() : request.endTime();
        if (!start.isBefore(end)) throw new BadRequestException("Start time must be before end time");
        SlotRequestDTO proposed = new SlotRequestDTO(assignments.get(0).getId(), term.getId(), day, start, end,
                request.room() == null ? slot.getRoom() : request.room(), request.replaceConflict(), ids(assignments));
        ensureNoClash(proposed, term.getId(), id, assignments);
        applyAssignments(slot, assignments); slot.setTerm(term); slot.setDayOfWeek(day); slot.setStartTime(start); slot.setEndTime(end);
        if (request.room() != null) slot.setRoom(ValidationUtils.trimOrNull(request.room()));
        TimetableSlot saved = timetableSlotRepository.save(slot);
        timetableSlotEvents.broadcastUpdated(timetableSlotMapper.toResponse(saved));
        return saved;
    }

    @Transactional(readOnly = true)
    public SlotAvailabilityResponseDTO checkAvailability(SlotRequestDTO request, Long excludeSlotId) {
        validate(request);
        List<TeachingAssignment> assignments = resolveAssignments(request);
        Clashes clashes = findClashes(request, request.termId(), excludeSlotId, assignments);
        return new SlotAvailabilityResponseDTO(clashes.blockedReason() == null, clashes.blockedReason(),
                clashes.teacherSlots().stream().map(this::toConflict).toList());
    }

    private void validate(SlotRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonNull(request.termId(), "Term");
        ValidationUtils.requireNonNull(request.dayOfWeek(), "Day of week");
        ValidationUtils.requireNonNull(request.startTime(), "Start time");
        ValidationUtils.requireNonNull(request.endTime(), "End time");
        if (!hasAssignments(request)) throw new BadRequestException("Select at least one teacher and subject");
        if (!request.startTime().isBefore(request.endTime())) throw new BadRequestException("Start time must be before end time");
    }
    private boolean hasAssignments(SlotRequestDTO r) { return r != null && ((r.assignmentIds()!=null && !r.assignmentIds().isEmpty()) || r.assignmentId()!=null); }
    private List<TeachingAssignment> resolveAssignments(SlotRequestDTO request) {
        List<Long> ids = request.assignmentIds()!=null && !request.assignmentIds().isEmpty() ? request.assignmentIds() : List.of(request.assignmentId());
        List<TeachingAssignment> list = ids.stream().filter(Objects::nonNull).distinct().map(entityResolver::resolveTeachingAssignment).toList();
        if (list.isEmpty()) throw new BadRequestException("Select at least one teacher and subject");
        TeachingAssignment first = list.get(0);
        boolean sameLesson = list.stream().allMatch(a -> a.getClassRoom().getId().equals(first.getClassRoom().getId()) && a.getSubject().getId().equals(first.getSubject().getId()) && a.getSession().getId().equals(first.getSession().getId()));
        if (!sameLesson) throw new BadRequestException("All selected teachers must be assigned to the same subject, class and academic session.");
        return list;
    }
    private void applyAssignments(TimetableSlot slot, List<TeachingAssignment> assignments) {
        slot.setAssignment(assignments.get(0));
        slot.setAdditionalAssignments(new LinkedHashSet<>(assignments.subList(1, assignments.size())));
    }
    private List<TeachingAssignment> allAssignments(TimetableSlot slot) {
        List<TeachingAssignment> result = new ArrayList<>(); result.add(slot.getAssignment());
        if (slot.getAdditionalAssignments()!=null) result.addAll(slot.getAdditionalAssignments()); return result;
    }
    private List<Long> ids(List<TeachingAssignment> a) { return a.stream().map(TeachingAssignment::getId).toList(); }
    private void ensureNoClash(SlotRequestDTO request, Long termId, Long ignoreSlotId, List<TeachingAssignment> assignments) {
        Clashes clashes = findClashes(request, termId, ignoreSlotId, assignments);
        if (clashes.blockedReason()!=null) throw new ConflictException(clashes.blockedReason());
        if (clashes.teacherSlots().isEmpty()) return;
        if (!Boolean.TRUE.equals(request.replaceConflict())) throw new ConflictException(describe(clashes.teacherSlots()) + " Confirm to replace it with this lesson.");
        for (TimetableSlot old : clashes.teacherSlots()) { timetableSlotRepository.delete(old); timetableSlotEvents.broadcastDeleted(old.getId()); }
        timetableSlotRepository.flush();
    }
    private void requireCurrentSession(Term term) { if (term==null || term.getSession()==null || !Boolean.TRUE.equals(term.getSession().getIsCurrent())) throw new BadRequestException("Only the current academic session timetable can be edited."); }
    private String describe(List<TimetableSlot> slots) { return slots.stream().map(slot -> allAssignments(slot).stream().map(a -> a.getTeacher().getUser().getFullName()).collect(Collectors.joining(", ")) + " is already teaching " + slot.getAssignment().getSubject().getName() + " in " + slot.getAssignment().getClassRoom().getName() + " on " + slot.getDayOfWeek() + " from " + slot.getStartTime() + " to " + slot.getEndTime() + ".").collect(Collectors.joining(" ")); }
    private TeacherConflictDTO toConflict(TimetableSlot slot) { TeachingAssignment a=slot.getAssignment(); return new TeacherConflictDTO(slot.getId(), allAssignments(slot).stream().map(x->x.getTeacher().getUser().getFullName()).collect(Collectors.joining(", ")), a.getClassRoom().getName(), a.getSubject().getName(), slot.getDayOfWeek().name(), slot.getStartTime(), slot.getEndTime()); }
    private record Clashes(String blockedReason, List<TimetableSlot> teacherSlots) {}
    private Clashes findClashes(SlotRequestDTO request, Long termId, Long ignoreSlotId, List<TeachingAssignment> assignments) {
        String blocked=null; List<TimetableSlot> teacherSlots=new ArrayList<>();
        Set<Long> teacherIds=assignments.stream().map(a->a.getTeacher().getId()).collect(Collectors.toSet());
        TeachingAssignment primary=assignments.get(0);
        for (TimetableSlot existing : timetableSlotRepository.findByTermIdOrderByStartTimeAsc(termId)) {
            if (Objects.equals(existing.getId(), ignoreSlotId) || existing.getDayOfWeek()!=request.dayOfWeek()) continue;
            if (!request.startTime().isBefore(existing.getEndTime()) || !request.endTime().isAfter(existing.getStartTime())) continue;
            List<TeachingAssignment> existingAssignments=allAssignments(existing);
            if (existing.getAssignment().getClassRoom().getId().equals(primary.getClassRoom().getId())) blocked="This class already has a lesson at that time. Edit or delete it first.";
            else if (existingAssignments.stream().anyMatch(a->teacherIds.contains(a.getTeacher().getId()))) teacherSlots.add(existing);
            else if (blocked==null && request.room()!=null && request.room().equalsIgnoreCase(existing.getRoom())) blocked=existing.getRoom()+" is already booked at that time";
        }
        return new Clashes(blocked, teacherSlots);
    }
}
