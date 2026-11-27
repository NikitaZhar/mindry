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

    @Test
    void codeTabsGetLabelsAndCalloutTableBecomesList() {
        String html = """
                <html><body><article>
                <p>Load the context.</p>
                <div id="_tabs_1" class="openblock tabs is-sync is-loading"><div class="content">
                  <div class="ulist tablist"><ul>
                    <li id="_tabs_1_java" class="tab"><p>Java</p></li>
                    <li id="_tabs_1_kotlin" class="tab"><p>Kotlin</p></li></ul></div>
                  <div class="tabpanel" aria-labelledby="_tabs_1_java"><div class="listingblock"><div class="content">
                    <pre class="highlightjs highlight"><code class="language-java hljs">var context = load();</code></pre></div></div></div>
                  <div class="tabpanel" aria-labelledby="_tabs_1_kotlin"><div class="listingblock"><div class="content">
                    <pre class="highlightjs highlight"><code class="language-kotlin hljs">val context = load()</code></pre></div></div></div>
                </div></div>
                <div class="colist arabic"><table><tbody>
                  <tr><td><i class="conum" data-value="1"></i><b>1</b></td><td>The <code>id</code> attribute names the bean.</td></tr>
                  <tr><td><i class="conum" data-value="2"></i><b>2</b></td><td>The <code>class</code> attribute is its type.</td></tr>
                </tbody></table></div>
                </article></body></html>""";

        String markdown = HtmlMarkdown.convert(PageContent.extract(Jsoup.parse(html, URL)).html());

        assertThat(markdown).contains("**Java**").contains("```java\nvar context = load();\n```")
                .contains("**Kotlin**").contains("```kotlin\nval context = load()\n```")
                .contains("1. The `id` attribute names the bean.").contains("2. The `class` attribute is its type.")
                .doesNotContain("- Java").doesNotContain("|");
        assertThat(markdown.indexOf("**Java**")).isLessThan(markdown.indexOf("```java"));
        assertThat(markdown.indexOf("**Kotlin**")).isLessThan(markdown.indexOf("```kotlin"));
    }
}
