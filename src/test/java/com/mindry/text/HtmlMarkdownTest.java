package com.mindry.text;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Перевод сохранённого HTML раздела в Markdown и обратно без потерь. */
class HtmlMarkdownTest {

    @Test
    void msLearnUnitBecomesMarkdown() {
        String markdown = HtmlMarkdown.convert("""
                <h2>Cloud Shell tools</h2>
                <p>Use <strong>Bash</strong> or <a href="https://learn.microsoft.com/x">PowerShell</a> with <code>az</code>.</p>
                <div class="NOTE"><p>Note</p><p>Classic mode only.</p></div>
                <div class="variant"><p class="variant-label">Azure CLI</p><pre><code class="lang-azurecli">az login
                </code></pre></div>
                <ul><li>First</li><li>Second<ul><li>Inner</li></ul></li></ul>
                <table><thead><tr><th>Category</th><th>Name</th></tr></thead>
                <tbody><tr><td><strong>Linux</strong></td><td><code>bash</code><br><code>zsh</code></td></tr></tbody></table>
                <p><img src="/assets/7" alt="Shell"></p>
                """);

        assertThat(markdown).isEqualTo("""
                ## Cloud Shell tools

                Use **Bash** or [PowerShell](https://learn.microsoft.com/x) with `az`.

                > [!NOTE]
                > Classic mode only.

                **Azure CLI**

                ```azurecli
                az login
                ```

                - First
                - Second
                  - Inner

                | Category | Name |
                | --- | --- |
                | **Linux** | `bash`<br>`zsh` |

                ![Shell](/assets/7)""");
    }

    @Test
    void convertedMarkdownRendersToTheSameStructure() {
        String html = "<h2>Title</h2><p>Text with <em>stress</em> and List&lt;String&gt;.</p><pre><code class=\"language-java\">int a = 1;\n</code></pre>";

        String again = Markdown.toHtml(HtmlMarkdown.convert(html));

        assertThat(again).contains("<h2>Title</h2>", "<em>stress</em>", "List&lt;String&gt;", "<code class=\"language-java\">int a = 1;");
    }
}
