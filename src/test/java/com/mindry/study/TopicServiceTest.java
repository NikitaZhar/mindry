package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Правила {@link TopicService} без базы: репозиторий заменён заглушкой Mockito. */
class TopicServiceTest {

    private static final LocalDate EXAM = LocalDate.of(2027, 3, 15);

    private TopicRepository repository;
    private TopicService service;

    @BeforeEach
    void setUp() {
        repository = mock(TopicRepository.class);
        service = new TopicService(repository);
    }

    @Test
    void listsTitlesAlphabeticallyIgnoringCase() {
        when(repository.findAll()).thenReturn(List.of(
                new Topic(1, "REST API", null, null),
                new Topic(2, "java в Azure", null, null),
                new Topic(3, "AZ-104", "сдать AZ-104", EXAM)));

        assertThat(service.list()).extracting(Topic::title).containsExactly("AZ-104", "java в Azure", "REST API");
    }

    @Test
    void noTopicsEmptyList() {
        when(repository.findAll()).thenReturn(List.of());

        assertThat(service.list()).isEmpty();
    }

    @Test
    void createTrimsTitleAndGoalAndKeepsDeadline() {
        when(repository.insert(anyString(), any(), any())).thenReturn(4L);

        assertThat(service.create(form("  AZ-104 ", "  сдать AZ-104\n", EXAM))).isEqualTo(4);
        verify(repository).insert("AZ-104", "сдать AZ-104", EXAM);
    }

    @Test
    void blankGoalIsNotSet() {
        when(repository.update(anyLong(), anyString(), any(), any())).thenReturn(1);

        service.update(4, form("AZ-104", "   ", null));

        verify(repository).update(4, "AZ-104", null, null);
    }

    @Test
    void updateOrDeleteOfMissingTopicIsNotFound() {
        when(repository.update(anyLong(), anyString(), any(), any())).thenReturn(0);
        when(repository.delete(anyLong())).thenReturn(0);

        assertThatThrownBy(() -> service.update(9, form("AZ-104", null, null)))
                .isInstanceOf(TopicNotFoundException.class);
        assertThatThrownBy(() -> service.delete(9)).isInstanceOf(TopicNotFoundException.class);
    }

    private static TopicForm form(String title, String goal, LocalDate deadline) {
        TopicForm form = new TopicForm();
        form.setTitle(title);
        form.setGoal(goal);
        form.setDeadline(deadline);
        return form;
    }
}
