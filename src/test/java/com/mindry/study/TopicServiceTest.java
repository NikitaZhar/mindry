package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Правила {@link TopicService} без базы: репозиторий заменён заглушкой Mockito. */
class TopicServiceTest {

    private TopicRepository repository;
    private TopicService service;

    @BeforeEach
    void setUp() {
        repository = mock(TopicRepository.class);
        service = new TopicService(repository);
    }

    @Test
    void groupsByStateInStateOrderAndTitlesAlphabeticallyIgnoringCase() {
        when(repository.findAll()).thenReturn(List.of(
                new Topic(1, "REST API", TopicState.POSTPONED),
                new Topic(2, "java в Azure", TopicState.STUDYING),
                new Topic(3, "AZ-104", TopicState.STUDYING)));

        List<StateGroup> groups = service.groupedByState();

        assertThat(groups).extracting(StateGroup::state).containsExactly(TopicState.STUDYING, TopicState.POSTPONED);
        assertThat(groups.get(0).topics()).extracting(Topic::title).containsExactly("AZ-104", "java в Azure");
    }

    @Test
    void noTopicsNoGroups() {
        when(repository.findAll()).thenReturn(List.of());

        assertThat(service.groupedByState()).isEmpty();
    }

    @Test
    void createTrimsTitle() {
        when(repository.insert(anyString(), any())).thenReturn(4L);

        assertThat(service.create(form("  AZ-104 ", TopicState.REVIEWING))).isEqualTo(4);
        verify(repository).insert("AZ-104", TopicState.REVIEWING);
    }

    @Test
    void updateOrDeleteOfMissingTopicIsNotFound() {
        when(repository.update(anyLong(), anyString(), any())).thenReturn(0);
        when(repository.delete(anyLong())).thenReturn(0);

        assertThatThrownBy(() -> service.update(9, form("AZ-104", TopicState.DONE)))
                .isInstanceOf(TopicNotFoundException.class);
        assertThatThrownBy(() -> service.delete(9)).isInstanceOf(TopicNotFoundException.class);
    }

    private static TopicForm form(String title, TopicState state) {
        TopicForm form = new TopicForm();
        form.setTitle(title);
        form.setState(state);
        return form;
    }
}
