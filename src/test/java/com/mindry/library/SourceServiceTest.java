package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/** Правила {@link SourceService} без базы: репозиторий заменён заглушкой Mockito. */
class SourceServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 26);

    private SourceRepository repository;
    private SourceService service;

    @BeforeEach
    void setUp() {
        repository = mock(SourceRepository.class);
        service = new SourceService(repository);
        when(repository.findTechnologyIgnoreCase(anyString(), anyLong())).thenReturn(Optional.empty());
    }

    @Test
    void groupsByTechnologyAlphabeticallyIgnoringCase() {
        when(repository.findAll()).thenReturn(List.of(
                source(1, "Spring in Action", "Spring"),
                source(2, "deploy ARM templates", "Azure"),
                source(3, "Cloud Shell", "Azure"),
                source(4, "Pro Spring 6", "Spring")));

        List<TechnologyGroup> groups = service.groupedByTechnology();

        assertThat(groups).extracting(TechnologyGroup::technology).containsExactly("Azure", "Spring");
        assertThat(titles(groups.get(0))).containsExactly("Cloud Shell", "deploy ARM templates");
        assertThat(titles(groups.get(1))).containsExactly("Pro Spring 6", "Spring in Action");
    }

    @Test
    void emptyLibraryHasNoGroups() {
        when(repository.findAll()).thenReturn(List.of());

        assertThat(service.groupedByTechnology()).isEmpty();
    }

    @Test
    void createKeepsRecordedSpellingOfTechnologyAndTrimsFields() {
        when(repository.findTechnologyIgnoreCase("azure", 0)).thenReturn(Optional.of("Azure"));
        when(repository.insert(any(), any())).thenReturn(7L);

        long id = service.create(form("  Cloud Shell ", " azure ", "  ", ""));

        assertThat(id).isEqualTo(7);
        verify(repository).insert(new SourceCard("Cloud Shell", SourceKind.COURSE, "Azure", null, null), DAY);
    }

    @Test
    void createWithRecordedAddressIsRejected() {
        when(repository.insert(any(), any())).thenThrow(new DuplicateKeyException("lib_source_address_key"));

        assertThatThrownBy(() -> service.create(form("Cloud Shell", "Azure", null, "https://learn.microsoft.com/x")))
                .isInstanceOf(DuplicateAddressException.class);
    }

    @Test
    void updateComparesTechnologyWithOtherSourcesOnly() {
        when(repository.update(eq(5L), any())).thenReturn(1);

        service.update(5, form("Cloud Shell", "AZURE", "2026", null));

        verify(repository).findTechnologyIgnoreCase("AZURE", 5);
        verify(repository).update(5, new SourceCard("Cloud Shell", SourceKind.COURSE, "AZURE", "2026", null));
    }

    @Test
    void updateOfMissingSourceFails() {
        when(repository.update(eq(9L), any())).thenReturn(0);

        assertThatThrownBy(() -> service.update(9, form("Cloud Shell", "Azure", null, null)))
                .isInstanceOf(SourceNotFoundException.class);
    }

    @Test
    void missingSourceIsNotFound() {
        when(repository.findById(9)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(9)).isInstanceOf(SourceNotFoundException.class);
    }

    @Test
    void deleteOfMissingSourceFails() {
        when(repository.delete(9)).thenReturn(0);

        assertThatThrownBy(() -> service.delete(9)).isInstanceOf(SourceNotFoundException.class);
    }

    private static Source source(long id, String title, String technology) {
        return new Source(id, new SourceCard(title, SourceKind.BOOK, technology, null, null), DAY);
    }

    private static List<String> titles(TechnologyGroup group) {
        return group.sources().stream().map(source -> source.card().title()).toList();
    }

    private static SourceForm form(String title, String technology, String productVersion, String address) {
        SourceForm form = SourceForm.empty(DAY);
        form.setTitle(title);
        form.setKind(SourceKind.COURSE);
        form.setTechnology(technology);
        form.setProductVersion(productVersion);
        form.setAddress(address);
        return form;
    }
}
