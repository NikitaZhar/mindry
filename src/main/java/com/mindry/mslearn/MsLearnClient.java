package com.mindry.mslearn;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.mindry.library.ImportException;
import com.mindry.library.ImportedFile;

/**
 * Запросы к learn.microsoft.com: страницы, рисунки, каталог. У каждого запроса таймаут; повторов нет —
 * при ошибке пользователь видит сообщение и может повторить импорт сам.
 */
@Component
public class MsLearnClient {

    private static final Logger log = LoggerFactory.getLogger(MsLearnClient.class);
    private static final int OK = 200;
    private static final String USER_AGENT = "Mindry/0.1 (personal study library)";
    private static final String DEFAULT_IMAGE_TYPE = "application/octet-stream";

    private final HttpClient http;
    private final Duration requestTimeout;
    private final String catalogUrl;
    private final String locale;

    public MsLearnClient(@Value("${mindry.mslearn.connect-timeout}") Duration connectTimeout,
                         @Value("${mindry.mslearn.request-timeout}") Duration requestTimeout,
                         @Value("${mindry.mslearn.catalog-url}") String catalogUrl,
                         @Value("${mindry.mslearn.locale}") String locale) {
        this.http = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.requestTimeout = requestTimeout;
        this.catalogUrl = catalogUrl;
        this.locale = locale;
    }

    /**
     * @param url адрес страницы
     * @return страница; адрес — окончательный, после перенаправлений
     * @throws ImportException если сайт не ответил или ответил не 200
     */
    public FetchedPage page(String url) {
        HttpResponse<String> response = send(url, HttpResponse.BodyHandlers.ofString());
        return new FetchedPage(response.uri().toString(), response.body());
    }

    /**
     * Ответ каталога MS Learn для одного элемента.
     *
     * @param type вид элемента в каталоге: {@code learningPaths} или {@code modules}
     * @param uid  идентификатор элемента
     * @return JSON ответа
     * @throws ImportException если каталог не ответил
     */
    public String catalog(String type, String uid) {
        String url = catalogUrl + "?type=" + type + "&locale=" + locale
                + "&uid=" + URLEncoder.encode(uid, StandardCharsets.UTF_8);
        return send(url, HttpResponse.BodyHandlers.ofString()).body();
    }

    /**
     * @param url полный адрес рисунка
     * @return рисунок или пусто, если он не скачался (тогда в тексте остаётся ссылка на сайт)
     */
    public Optional<ImportedFile> image(String url) {
        try {
            HttpResponse<byte[]> response = send(url, HttpResponse.BodyHandlers.ofByteArray());
            String type = response.headers().firstValue("Content-Type").orElse(DEFAULT_IMAGE_TYPE);
            return Optional.of(new ImportedFile(url, type, response.body()));
        } catch (ImportException failed) {
            log.warn("image not downloaded url={} reason={}", url, failed.getMessage());
            return Optional.empty();
        }
    }

    private <T> HttpResponse<T> send(String url, HttpResponse.BodyHandler<T> body) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(requestTimeout)
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();
        try {
            HttpResponse<T> response = http.send(request, body);
            if (response.statusCode() != OK) {
                throw new ImportException("Сайт ответил кодом " + response.statusCode() + " на " + url);
            }
            return response;
        } catch (IOException failed) {
            throw new ImportException("Нет ответа от learn.microsoft.com (" + failed.getMessage() + "): " + url, failed);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new ImportException("Импорт прерван", interrupted);
        }
    }

    /**
     * @param url  окончательный адрес страницы
     * @param html HTML страницы
     */
    public record FetchedPage(String url, String html) {
    }
}
