package com.app.meridian.prefect;

import com.app.meridian.branch.BranchContext;
import com.app.meridian.classroom.enums.Level;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.student.enums.StudentStatus;
import com.app.meridian.student.services.GetCurrentStudent;
import com.app.meridian.term.services.GetActiveTerm;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/prefects")
public class PrefectController {

    private final PrefectPostRepository posts;
    private final PrefectAssignmentRepository assignments;
    private final EnrollmentRepository enrollments;
    private final StudentRepository students;
    private final GetActiveTerm getActiveTerm;
    private final GetCurrentStudent getCurrentStudent;

    /**
     * A post and, when one branch is selected, who holds it. The holder fields are filled on the way out only;
     * a request body (create / assign) needs just title, section and studentId.
     */
    public record PostDTO(Long id, String title, PrefectPost.Section section, Long studentId,
                          String studentName, String studentNo, String className) {}

    /**
     * One student on the assign list, and the post they already hold (if any). {@code eligible} is false
     * for a student in the other section (a junior cannot be a senior prefect), who is listed but cannot be picked.
     */
    public record CandidateDTO(Long id, String fullName, String studentNo, String className, String heldPost, boolean eligible) {}

    public record CandidatePage(List<CandidateDTO> data, long total, int page, int limit, int totalPages) {}

    /** Every post the superadmin has created, with its holder in the selected branch. */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<PostDTO> list() {
        // In "All branches" several branches may hold the same post, so no holder is shown.
        boolean oneBranch = BranchContext.current() > 0;
        Map<Long, Long> holderByPost = new HashMap<>();
        Map<Long, Student> studentsById = new HashMap<>();
        if (oneBranch) {
            assignments.findAll().forEach(a -> holderByPost.putIfAbsent(a.getPost().getId(), a.getStudentId()));
            students.findAllById(holderByPost.values()).forEach(s -> studentsById.put(s.getId(), s));
        }
        return posts.findAll(Sort.by("id")).stream()
                .map(post -> {
                    Long holderId = holderByPost.get(post.getId());
                    return dto(post, holderId, holderId == null ? null : studentsById.get(holderId));
                })
                .toList();
    }

    /**
     * Every active student of the branch enrolled this session, searchable by name or student number.
     * Students in the post's section (junior or senior) come first; the others are listed after them,
     * marked not eligible. Students who already hold another post carry that post's title so the screen
     * can show why they cannot be picked.
     */
    @GetMapping("/{id}/students")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public CandidatePage candidates(@PathVariable Long id,
                                    @RequestParam(required = false) String search,
                                    @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "10") int limit) {
        if (BranchContext.current() <= 0) {
            throw new BadRequestException("Select a branch before assigning prefects");
        }
        PrefectPost post = find(id);
        Long sessionId = getActiveTerm.get().getSession().getId();
        boolean junior = post.getSection() == PrefectPost.Section.JUNIOR;
        List<Level> levels = Arrays.stream(Level.values())
                .filter(level -> level.name().startsWith("J") == junior)
                .toList();
        String needle = search == null ? "" : search.trim().toLowerCase();
        int size = Math.min(Math.max(limit, 1), 50);
        int index = Math.max(page - 1, 0);

        Specification<Enrollment> everyone = activeStudents(sessionId, levels, needle);
        Page<Enrollment> found = enrollments.findAll(everyone, PageRequest.of(index, size));

        Map<Long, String> held = new HashMap<>();
        assignments.findAll().forEach(a -> held.put(a.getStudentId(), a.getPost().getTitle()));
        List<CandidateDTO> data = found.getContent().stream()
                .map(e -> new CandidateDTO(
                        e.getStudent().getId(),
                        e.getStudent().getUser().getFullName(),
                        e.getStudent().getStudentNo(),
                        e.getClassRoom().getName(),
                        held.get(e.getStudent().getId()),
                        levels.contains(e.getClassRoom().getLevel())))
                .toList();
        return new CandidatePage(data, found.getTotalElements(), index + 1, size, found.getTotalPages());
    }

    /**
     * Active students enrolled in the session, optionally matching a name or number. Those at the
     * {@code firstLevels} (the post's section) are sorted ahead of the rest, then alphabetically.
     */
    private Specification<Enrollment> activeStudents(Long sessionId, List<Level> firstLevels, String needle) {
        return (root, query, cb) -> {
            Path<Object> student = root.get("student");
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("session").get("id"), sessionId));
            where.add(cb.equal(student.get("status"), StudentStatus.ACTIVE));
            if (!needle.isEmpty()) {
                String like = "%" + needle + "%";
                where.add(cb.or(
                        cb.like(cb.lower(student.get("studentNo")), like),
                        cb.like(cb.lower(student.get("user").get("fullName")), like)));
            }
            // Ordering is skipped for the count query, which has nothing to order.
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(
                        cb.asc(cb.<Integer>selectCase()
                                .when(root.get("classRoom").get("level").in(firstLevels), 0)
                                .otherwise(1)),
                        cb.asc(student.get("user").get("fullName")));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPERADMIN')")
    public PostDTO create(@RequestBody PostDTO request) {
        if (request.title() == null || request.title().isBlank() || request.section() == null) {
            throw new BadRequestException("Title and section are required");
        }
        if (posts.existsBySectionAndTitleIgnoreCase(request.section(), request.title().trim())) {
            throw new BadRequestException("That post already exists");
        }
        PrefectPost post = new PrefectPost();
        post.setTitle(request.title().trim());
        post.setSection(request.section());
        return dto(posts.save(post), null, null);
    }

    /** Assigns a student to the post, or clears it when studentId is null. */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public PostDTO assign(@PathVariable Long id, @RequestBody PostDTO request) {
        if (BranchContext.current() <= 0) {
            throw new BadRequestException("Select a branch before assigning prefects");
        }
        PrefectPost post = find(id);
        Long studentId = request.studentId();
        var held = assignments.findByPostId(id).stream().findFirst();
        if (studentId == null) {
            held.ifPresent(assignments::delete);
            return dto(post, null, null);
        }
        if (section(studentId) != post.getSection()) {
            throw new BadRequestException("Choose a student currently in the " + post.getSection().name().toLowerCase() + " school");
        }
        if (assignments.findByStudentId(studentId).stream().anyMatch(a -> !a.getPost().getId().equals(id))) {
            throw new BadRequestException("That student already holds a prefect post");
        }
        PrefectAssignment assignment = held.orElseGet(PrefectAssignment::new);
        assignment.setPost(post);
        assignment.setStudentId(studentId);
        assignments.save(assignment);
        return dto(post, studentId, students.findById(studentId).orElse(null));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SUPERADMIN')")
    @Transactional
    public void delete(@PathVariable Long id) {
        posts.delete(find(id));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public List<PostDTO> mine() {
        Long me = getCurrentStudent.get().getId();
        PrefectPost.Section current = section(me);
        return assignments.findByStudentId(me).stream().map(PrefectAssignment::getPost)
                .filter(p -> p.getSection() == current).map(p -> dto(p, me, null)).toList();
    }

    private PrefectPost.Section section(Long studentId) {
        return enrollments.findByStudentIdAndSessionId(studentId, getActiveTerm.get().getSession().getId())
                .map(e -> e.getClassRoom().getLevel().name().startsWith("J")
                        ? PrefectPost.Section.JUNIOR : PrefectPost.Section.SENIOR)
                .orElse(null);
    }

    private PrefectPost find(Long id) {
        return posts.findById(id).orElseThrow(() -> new NotFoundException("Post not found"));
    }

    private static PostDTO dto(PrefectPost p, Long studentId, Student holder) {
        return new PostDTO(p.getId(), p.getTitle(), p.getSection(), studentId,
                holder == null ? null : holder.getUser().getFullName(),
                holder == null ? null : holder.getStudentNo(),
                holder == null || holder.getCurrentClass() == null ? null : holder.getCurrentClass().getName());
    }
}
