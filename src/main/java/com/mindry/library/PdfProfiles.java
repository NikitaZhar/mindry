package com.mindry.library;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindry.library.PdfProfileRepository.FileFingerprint;
import com.mindry.library.PdfProfileRepository.Stored;
import com.mindry.pdfparse.BookParser;
import com.mindry.pdfparse.BookProfile;

/**
 * Профиль книги PDF у источника (§183, технический проект §5а): строится по всем страницам файла один раз и берётся
 * для каждого следующего фрагмента. Строится заново и перезаписывается, если у фрагмента другой файл (отпечаток
 * SHA-256 содержимого) или изменился код разбора (отпечаток классов {@code com.mindry.pdfparse}) — без ручных правок.
 */
@Service
public class PdfProfiles {

    private static final String SHA_256 = "SHA-256";
    /** Классы нового разбора — по ним отпечаток кода; {@code classpath:} находит их и в каталоге, и в jar. */
    private static final String PARSER_CLASSES = "classpath:com/mindry/pdfparse/*.class";

    private final PdfProfileRepository profiles;
    private final ObjectMapper json;
    private final String code;

    /**
     * Отпечаток кода разбора считается один раз — при создании сервиса (запуск приложения).
     *
     * @throws UncheckedIOException если классы разбора не читаются
     */
    public PdfProfiles(PdfProfileRepository profiles, ObjectMapper json) {
        this.profiles = profiles;
        this.json = json;
        this.code = codeFingerprint();
    }

    /**
     * @param sourceId  источник
     * @param pdf       содержимое файла
     * @param pageCount страниц в файле
     * @return сохранённый профиль, если он построен по этому файлу этим кодом; иначе — построенный заново и сохранённый
     * @throws IOException           если файл не читается
     * @throws IllegalStateException если профиль не строится (в файле нет текста — скан)
     */
    public BookProfile of(long sourceId, byte[] pdf, int pageCount) throws IOException {
        FileFingerprint file = new FileFingerprint(HexFormat.of().formatHex(digest().digest(pdf)), pageCount);
        Optional<BookProfile> stored = profiles.find(sourceId)
                .filter(saved -> saved.file().equals(file) && saved.code().equals(code))
                .flatMap(saved -> read(saved.profile()));
        if (stored.isPresent()) {
            return stored.get();
        }
        BookProfile built = BookParser.profile(pdf);
        profiles.save(sourceId, new Stored(file, code, write(built)));
        return built;
    }

    /** @return профиль из JSON; пусто — JSON не читается в нынешний {@link BookProfile}: профиль строится заново */
    private Optional<BookProfile> read(String saved) {
        try {
            return Optional.of(json.readValue(saved, BookProfile.class));
        } catch (JsonProcessingException outdated) {
            return Optional.empty();
        }
    }

    private String write(BookProfile profile) {
        try {
            return json.writeValueAsString(profile);
        } catch (JsonProcessingException unexpected) {
            throw new IllegalStateException("Профиль книги не записывается в JSON", unexpected);
        }
    }

    /**
     * @return SHA-256 имён и байтов классов {@code com.mindry.pdfparse} по порядку имён: другой — после любой правки
     *         разбора, включая правки, профиля не касающиеся (тогда профиль строится заново один лишний раз)
     */
    static String codeFingerprint() {
        MessageDigest digest = digest();
        try {
            Resource[] classes = new PathMatchingResourcePatternResolver().getResources(PARSER_CLASSES);
            Arrays.sort(classes, Comparator.comparing(resource -> Objects.requireNonNullElse(resource.getFilename(), "")));
            for (Resource resource : classes) {
                digest.update(Objects.requireNonNullElse(resource.getFilename(), "").getBytes(StandardCharsets.UTF_8));
                try (InputStream bytes = resource.getInputStream()) {
                    digest.update(bytes.readAllBytes());
                }
            }
        } catch (IOException unreadable) {
            throw new UncheckedIOException("Классы разбора PDF не читаются", unreadable);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest digest() {
        try {
            return MessageDigest.getInstance(SHA_256);
        } catch (NoSuchAlgorithmException absent) {
            // SHA-256 обязана быть в любой Java (документация MessageDigest) — сюда не попасть.
            throw new IllegalStateException(absent);
        }
    }
}
