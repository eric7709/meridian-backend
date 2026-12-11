package com.app.meridian.prefect;

import com.app.meridian.branch.BranchContext;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.student.services.GetCurrentStudent;
import com.app.meridian.term.services.GetActiveTerm;
import java.util.List;
import lombok.RequiredArgsConstructor;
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
    private final GetActiveTerm getActiveTerm;
    private final GetCurrentStudent getCurrentStudent;

    public record PostDTO(Long id, String title, PrefectPost.Section section, Long studentId) {}

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<PostDTO> list() {
        // In "All branches" several branches may hold the same post, so no holder is shown.
        boolean oneBranch = BranchContext.current() > 0;
        return posts.findAll().stream().map(post -> dto(post, oneBranch
                ? assignments.findByPostId(post.getId()).stream().map(PrefectAssignment::getStudentId).findFirst().orElse(null)
                : null)).toList();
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
        return dto(posts.save(post), null);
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
            return dto(post, null);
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
        return dto(post, studentId);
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
                .filter(p -> p.getSection() == current).map(p -> dto(p, me)).toList();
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

    private static PostDTO dto(PrefectPost p, Long studentId) {
        return new PostDTO(p.getId(), p.getTitle(), p.getSection(), studentId);
    }
}
