package com.app.meridian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.app.meridian.schoolSettings.SchoolSettings;
import com.app.meridian.schoolSettings.SchoolSettingsRepository;
import com.app.meridian.schoolSettings.services.GetSchoolSettings;

/**
 * There is no create endpoint for the settings row on purpose: the table holds one row and the first
 * read creates it. Seeding fills it with demo content in dev; a real deployment runs with
 * {@code meridian.seed.enabled=false} and relies on this.
 *
 * <p>Plain unit test rather than a full context: the read is cached and the test database is shared,
 * which makes an integration test of "the table is empty" fight both.
 */
class SchoolSettingsDefaultsTest {

    @Test
    void theFirstReadCreatesTheOnlyRow() {
        SchoolSettingsRepository repository = mock(SchoolSettingsRepository.class);
        when(repository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
        when(repository.save(any(SchoolSettings.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SchoolSettings settings = new GetSchoolSettings(repository).get();

        assertThat(settings.getName()).isEqualTo("Meridian");
        assertThat(settings.getDepartmentsEnabled()).isTrue();
        assertThat(settings.getFeesEnabled()).isTrue();
        assertThat(settings.getCurrentTerm()).isNull(); // an admin picks the term
        verify(repository, times(1)).save(any(SchoolSettings.class));
    }

    @Test
    void anExistingRowIsNeverDuplicated() {
        SchoolSettings seed = new SchoolSettings();
        seed.setName("Meridian Demo College");
        seed.setFeesEnabled(Boolean.TRUE);
        seed.setDepartmentsEnabled(Boolean.FALSE);

        SchoolSettingsRepository repository = mock(SchoolSettingsRepository.class);
        when(repository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(seed));

        SchoolSettings settings = new GetSchoolSettings(repository).get();

        assertThat(settings).isSameAs(seed);
        verify(repository, times(0)).save(any(SchoolSettings.class));
    }
}
