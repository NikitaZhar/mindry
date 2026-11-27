package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Язык блоков кода фрагмента по технологии источника. */
class FragmentServiceTest {

    @Test
    void languageFollowsTechnology() {
        assertThat(FragmentService.language(" Java ")).isEqualTo("java");
        assertThat(FragmentService.language("Spring")).isEqualTo("java");
        assertThat(FragmentService.language("Azure")).isEmpty();
    }
}
