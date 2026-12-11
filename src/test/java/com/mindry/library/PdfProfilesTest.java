package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindry.library.PdfProfileRepository.FileFingerprint;
import com.mindry.library.PdfProfileRepository.Stored;
import com.mindry.pdfparse.BookProfile;

/**
 * Профиль книги у источника (§183) — без базы и без книги: сохранённый берётся, только если совпали отпечаток файла и
 * отпечаток кода разбора; иначе строится заново. Файл «не PDF»: попытка построить профиль — ошибка чтения файла.
 */
class PdfProfilesTest {

    private static final long SOURCE = 10;
    private static final int PAGES = 3;
    private static final byte[] NOT_PDF = "не PDF".getBytes(StandardCharsets.UTF_8);
    private static final BookProfile PROFILE = new BookProfile(
            new BookProfile.Text(10.5f, "Minion|10.5", 12.75f, 16.1f, 2.6f), new BookProfile.Code(11.5f, 5.19f),
            new BookProfile.Columns(new BookProfile.Column(72f, 400f, 80f), new BookProfile.Column(60f, 390f, 68f)),
            Set.of("chapter|top"), new BookProfile.HeadingStyles(Map.of("Myriad-Bold|14", 1), 3));

    private final ObjectMapper json = new ObjectMapper();
    private PdfProfileRepository repository;
    private PdfProfiles profiles;
    private FileFingerprint file;

    @BeforeEach
    void setUp() throws Exception {
        repository = mock(PdfProfileRepository.class);
        profiles = new PdfProfiles(repository, json);
        file = new FileFingerprint(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(NOT_PDF)), PAGES);
    }

    @Test
    void codeFingerprintIsStableSha256() {
        String code = PdfProfiles.codeFingerprint();
        assertThat(code).hasSize(64).matches("[0-9a-f]+").isEqualTo(PdfProfiles.codeFingerprint());
    }

    @Test
    void storedProfileOfSameFileAndCodeIsTakenWithoutReadingFile() throws Exception {
        when(repository.find(SOURCE)).thenReturn(Optional.of(
                new Stored(file, PdfProfiles.codeFingerprint(), json.writeValueAsString(PROFILE))));

        assertThat(profiles.of(SOURCE, NOT_PDF, PAGES)).isEqualTo(PROFILE);
        verify(repository, never()).save(anyLong(), any());
    }

    @Test
    void otherFileOtherCodeOrUnreadableJsonBuildProfileAgain() throws Exception {
        String code = PdfProfiles.codeFingerprint();
        String saved = json.writeValueAsString(PROFILE);
        for (Stored stored : new Stored[] {
                new Stored(new FileFingerprint("0".repeat(64), PAGES), code, saved),
                new Stored(file, "1".repeat(64), saved),
                new Stored(file, code, "{\"text\": 1}")}) {
            when(repository.find(SOURCE)).thenReturn(Optional.of(stored));
            assertThatThrownBy(() -> profiles.of(SOURCE, NOT_PDF, PAGES)).isInstanceOf(IOException.class);
        }
        when(repository.find(SOURCE)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> profiles.of(SOURCE, NOT_PDF, PAGES)).isInstanceOf(IOException.class);
    }
}
