package com.mindry.library;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Доступ к таблице {@code lib_asset} — рисункам разделов. Рисунок фрагмента PDF сначала черновой: принадлежит
 * источнику без раздела ({@code section_id is null}) и получает раздел при сохранении текста.
 */
@Repository
public class AssetRepository {

    private final JdbcClient jdbc;

    public AssetRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param sectionId раздел или {@code null} — черновой рисунок фрагмента
     * @return номер сохранённого рисунка
     */
    public long insert(long sourceId, Long sectionId, ImportedFile image) {
        return jdbc.sql("""
                        insert into lib_asset (source_id, section_id, source_url, content_type, data)
                        values (:sourceId, :sectionId, :sourceUrl, :contentType, :data)
                        returning id""")
                .param("sourceId", sourceId)
                .param("sectionId", sectionId)
                .param("sourceUrl", image.url())
                .param("contentType", image.contentType())
                .param("data", image.data())
                .query(Long.class).single();
    }

    /** Отдаёт черновые рисунки источника с этими номерами разделу. */
    public void attach(long sourceId, long sectionId, List<Long> ids) {
        jdbc.sql("""
                        update lib_asset set section_id = :sectionId
                        where source_id = :sourceId and section_id is null and id in (:ids)""")
                .param("sectionId", sectionId).param("sourceId", sourceId).param("ids", ids).update();
    }

    /** Рисунки этих разделов снова становятся черновыми рисунками источника (до пересборки разделов при правке). */
    public void detach(List<Long> sectionIds) {
        jdbc.sql("update lib_asset set section_id = null where section_id in (:ids)").param("ids", sectionIds).update();
    }

    /** Удаляет черновые рисунки источника, которые не попали ни в один раздел. */
    public void deleteDrafts(long sourceId) {
        jdbc.sql("delete from lib_asset where source_id = :sourceId and section_id is null")
                .param("sourceId", sourceId).update();
    }

    public Optional<Asset> findById(long id) {
        return jdbc.sql("select content_type, data from lib_asset where id = :id").param("id", id)
                .query((row, rowNumber) -> new Asset(row.getString("content_type"), row.getBytes("data")))
                .optional();
    }
}
