package com.mindry.webpage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

/** Вложенные страницы по меню сайта. */
class PageNavTest {

    private static final String BASE = "https://docs.spring.io/spring-framework/reference/core/";

    @Test
    void nestedItemsUnderCurrentPageInMenuOrder() {
        String html = """
                <html><body><nav class="nav-menu"><ul class="nav-list">
                  <li class="nav-item"><a href="../overview.html">Overview</a></li>
                  <li class="nav-item is-current-page"><button></button><a class="nav-link" href="beans.html">The IoC Container</a>
                    <ul class="nav-list">
                      <li><a href="beans/introduction.html">Introduction</a></li>
                      <li><a href="beans/dependencies.html">Dependencies</a>
                        <ul><li><a href="beans/dependencies/factory-collaborators.html">Dependency Injection</a></li>
                            <li><a href="beans/dependencies/factory-collaborators.html#anchor">Same page again</a></li></ul>
                      </li>
                      <li><span>Group without page</span><ul><li><a href="beans/scopes.html">Bean Scopes</a></li></ul></li>
                    </ul>
                  </li>
                </ul></nav>
                <main><a href="beans.html">The IoC Container</a><p>Text.</p></main></body></html>""";

        List<PageNav.Item> items = PageNav.subpages(Jsoup.parse(html, BASE + "beans.html"));

        assertThat(items).extracting(PageNav.Item::title).containsExactly("Introduction", "Dependencies", "Bean Scopes");
        assertThat(items.get(1).children()).extracting(PageNav.Item::url)
                .containsExactly(BASE + "beans/dependencies/factory-collaborators.html");
    }

    @Test
    void noMenuGivesNothing() {
        assertThat(PageNav.subpages(Jsoup.parse("<main><p>Text.</p></main>", BASE + "beans.html"))).isEmpty();
    }
}
