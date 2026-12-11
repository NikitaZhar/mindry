package com.mindry.library;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Доступ к таблице {@code lib_pdf_profile} — профилю книги PDF нового разбора у источника (§183): одна строка на
 * источник, удаляется вместе с ним.
 */
@Repository
public class PdfProfileRepository {

    private final JdbcClient jdbc;

    public PdfProfileRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Сохранённый профиль.
     *
     * @param file    отпечаток файла, по которому он построен
     * @param code    отпечаток кода разбора, которым он построен
     * @param profile профиль в JSON
     */
    public record Stored(FileFingerprint file, String code, String profile) {
    }

    /**
     * Отпечаток файла PDF.
     *
     * @param sha256    SHA-256 содержимого, 64 шестнадцатеричных знака
     * @param pageCount страниц в файле
     */
    public record FileFingerprint(String sha256, int pageCount) {
    }

    /** @return профиль источника; пусто — ещё не строился */
    public Optional<Stored> find(long sourceId) {
        return jdbc.sql("""
                        select sha256, page_count, code, profile::text as profile
                        from lib_pdf_profile where source_id = :sourceId""")
                .param("sourceId", sourceId)
                .query((row, rowNumber) -> new Stored(
                        new FileFingerprint(row.getString("sha256"), row.getInt("page_count")),
                        row.getString("code"), row.getString("profile")))
                .optional();
    }

    /**
     * Сохраняет профиль источника одним оператором: строки нет — вставка, есть — перезапись (другой файл или код).
     *
     * @param stored отпечатки и профиль в JSON
     */
    public void save(long sourceId, Stored stored) {
        jdbc.sql("""
                        insert into lib_pdf_profile (source_id, sha256, page_count, code, profile)
                        values (:sourceId, :sha256, :pageCount, :code, cast(:profile as jsonb))
                        on conflict (source_id) do update
                        set sha256 = excluded.sha256, page_count = excluded.page_count, code = excluded.code,
                            profile = excluded.profile, created_at = now()""")
                .param("sourceId", sourceId)
                .param("sha256", stored.file().sha256())
                .param("pageCount", stored.file().pageCount())
                .param("code", stored.code())
                .param("profile", stored.profile())
                .update();
    }
}
