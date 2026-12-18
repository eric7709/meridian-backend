package com.app.meridian.term;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.term.enums.TermName;
import com.app.meridian.term.services.CreateSessionTerms;

/** A new session gets First, Second and Third term, none of them started. */
class CreateSessionTermsTest {

    private final TermRepository terms = mock(TermRepository.class);
    private final CreateSessionTerms service = new CreateSessionTerms(terms);

    private AcademicSession session() {
        AcademicSession session = new AcademicSession();
        session.setId(5L);
        session.setLabel("2026/2027");
        return session;
    }

    @Test
    void allThreeTermsAreCreatedNotStarted() {
        when(terms.existsBySessionIdAndName(any(), any())).thenReturn(false);
        when(terms.save(any(Term.class))).thenAnswer(call -> call.getArgument(0));

        List<Term> created = service.ensureAll(session());

        assertThat(created).extracting(Term::getName)
                .containsExactly(TermName.FIRST, TermName.SECOND, TermName.THIRD);
        assertThat(created).allSatisfy(term -> {
            assertThat(term.getIsActive()).isFalse();
            assertThat(term.getIsLocked()).isTrue();
            assertThat(term.getAllowTeacherSubmission()).isFalse();
            assertThat(term.getAllowStudentView()).isFalse();
        });
    }

    @Test
    void aTermThatAlreadyExistsIsLeftAlone() {
        when(terms.existsBySessionIdAndName(5L, TermName.FIRST)).thenReturn(true);
        when(terms.existsBySessionIdAndName(5L, TermName.SECOND)).thenReturn(false);
        when(terms.existsBySessionIdAndName(5L, TermName.THIRD)).thenReturn(false);
        when(terms.save(any(Term.class))).thenAnswer(call -> call.getArgument(0));

        List<Term> created = service.ensureAll(session());

        assertThat(created).extracting(Term::getName).containsExactly(TermName.SECOND, TermName.THIRD);
    }

    @Test
    void nothingIsCreatedWhenAllThreeExist() {
        when(terms.existsBySessionIdAndName(any(), any())).thenReturn(true);

        assertThat(service.ensureAll(session())).isEmpty();
        verify(terms, never()).save(any(Term.class));
    }
}
