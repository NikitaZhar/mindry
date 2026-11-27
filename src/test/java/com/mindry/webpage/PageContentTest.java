package com.mindry.webpage;

import static org.assertj.core.api.Assertions.assertThat;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import com.mindry.text.HtmlMarkdown;

/** Основной текст веб-страницы. */
class PageContentTest {

    private static final String URL = "https://docs.spring.io/spring-framework/reference/web/webmvc.html";

    @Test
    void mainTextWithoutMenuWithAbsoluteImagesAndCallouts() {
        String html = """
                <html><head><title>Spring Web MVC :: Spring Framework</title></head><body>
                <nav><a href="/">Home</a></nav>
                <main><article class="doc">
                  <header><h1>Spring Web MVC</h1></header>
                  <p>Spring Web MVC is the original web framework.</p>
                  <div class="admonitionblock note"><table><tr><td class="icon">Note</td>
                    <td class="content">Servlet stack only.</td></tr></table></div>
                  <h2>DispatcherServlet</h2>
                  <img src="images/mvc-context.png" alt="Context">
                  <pre><code class="language-java">var x = 1;</code></pre>
                </article></main>
                <footer>Copyright</footer>
                </body></html>""";

        PageContent.Page page = PageContent.extract(Jsoup.parse(html, URL));

        assertThat(page.title()).isEqualTo("Spring Web MVC");
        assertThat(page.html()).doesNotContain("Home").doesNotContain("Copyright").doesNotContain("<h1>")
                .contains("https://docs.spring.io/spring-framework/reference/web/images/mvc-context.png");
        assertThat(HtmlMarkdown.convert(page.html()))
                .contains("> [!NOTE]").contains("Servlet stack only.")
                .contains("## DispatcherServlet")
                .contains("```java\nvar x = 1;\n```");
    }

    @Test
    void titleFromHeadWhenTextHasNoHeading() {
        PageContent.Page page = PageContent.extract(Jsoup.parse(
                "<html><head><title>Guide</title></head><body><main><p>Text.</p></main></body></html>", URL));

        assertThat(page.title()).isEqualTo("Guide");
        assertThat(page.html()).isEqualTo("<p>Text.</p>");
    }
}
