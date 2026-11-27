package com.mindry.library;

/**
 * Загрузка раздела с сайта по адресу. Библиотека не знает, откуда берутся разделы:
 * сейчас реализация одна — {@link com.mindry.mslearn.MsLearnLoader}.
 */
public interface SectionLoader {

    /**
     * @param address адрес раздела, как его ввёл пользователь
     * @return раздел со всеми вложенными разделами
     * @throws ImportException если адрес не подходит или сайт не ответил; сообщение — для пользователя
     */
    ImportedSection load(String address);
}
