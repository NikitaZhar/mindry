package com.mindry.mslearn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

import com.mindry.library.ImportException;

/** Разбор страниц MS Learn на коротких образцах, повторяющих вёрстку настоящих страниц (26.11.2026). */
class MsLearnPagesTest {

    private static final String MODULE = "https://learn.microsoft.com/en-us/training/modules/intro-to-azure-cloud-shell/";
    private static final String UNIT = MODULE + "3-how-azure-cloud-shell-works";

    @Test
    void trainingAddressIsRecognizedOtherPagesAreNot() {
        assertThat(MsLearnPages.isTraining("https://learn.microsoft.com/en-us/training/paths/az-104-manage-identities-governance/")).isTrue();
        assertThat(MsLearnPages.isTraining(" https://LEARN.microsoft.com/training/modules/intro-to-azure-fundamentals/ ")).isTrue();
        assertThat(MsLearnPages.isTraining("https://learn.microsoft.com/en-us/azure/role-based-access-control/overview")).isFalse();
        assertThat(MsLearnPages.isTraining("https://docs.spring.io/spring-framework/reference/core.html")).isFalse();
        assertThat(MsLearnPages.isTraining("не адрес")).isFalse();
    }

    @Test
    void normalizeAddsLocaleAndDropsQueryAndAnchor() {
        assertThat(MsLearnPages.normalize("https://learn.microsoft.com/training/paths/az-104-administrator-prerequisites/?WT.mc_id=x#top", "en-us"))
                .isEqualTo("https://learn.microsoft.com/en-us/training/paths/az-104-administrator-prerequisites/");
        assertThat(MsLearnPages.normalize(" " + UNIT + " ", "en-us")).isEqualTo(UNIT);
    }

    @Test
    void normalizeRejectsOtherSites() {
        assertThatThrownBy(() -> MsLearnPages.normalize("https://example.com/training/x", "en-us"))
                .isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> MsLearnPages.normalize("https://learn.microsoft.com/en-us/azure/cloud-shell/overview", "en-us"))
                .isInstanceOf(ImportException.class);
    }

    @Test
    void canonicalAddressComesFromPageAndHasNoQuery() {
        String html = "<html><head><link rel=\"canonical\" href=\"" + UNIT + "?tabs=cli\"></head></html>";
        assertThat(MsLearnPages.canonical(html, UNIT + "/")).isEqualTo(UNIT);
        assertThat(MsLearnPages.canonical("<html></html>", UNIT)).isEqualTo(UNIT);
    }

    @Test
    void readsModuleTopicPrerequisitesAndUnits() {
        Document module = Jsoup.parse("""
                <html><head><meta name="ms.topic" content="module"><meta name="description" content="What Cloud Shell does."></head>
                <body><h1>Introduction to Azure Cloud Shell</h1>
                <div class="prerequisites content"><h2>Prerequisites</h2>
                  <ul><li>Experience with Azure virtual machines (VMs)</li><li>Experience with Azure virtual networks</li></ul></div>
                <ul id="unit-list">
                  <li><a class="unit-title" href="1-introduction">Introduction</a></li>
                  <li><a class="unit-title" href="2-what-is-azure-cloud-shell">What is Azure Cloud Shell?</a></li>
                </ul></body></html>""", MODULE);

        assertThat(MsLearnPages.topic(module)).isEqualTo(MsLearnPages.Topic.MODULE);
        assertThat(MsLearnPages.title(module)).isEqualTo("Introduction to Azure Cloud Shell");
        assertThat(MsLearnPages.summary(module)).isEqualTo("What Cloud Shell does.");
        assertThat(MsLearnPages.prerequisites(module))
                .containsExactly("Experience with Azure virtual machines (VMs)", "Experience with Azure virtual networks");
        assertThat(MsLearnPages.unitUrls(module))
                .containsExactly(MODULE + "1-introduction", MODULE + "2-what-is-azure-cloud-shell");
    }

    @Test
    void unitHtmlKeepsTextAndLabelsBothCodeVersions() {
        Document unit = Jsoup.parse("""
                <html><body><h1 id="module-unit-title">How does Azure Cloud Shell work?</h1>
                <div id="module-unit-content">
                  <p>Open <a href="/en-us/cli/azure/">Azure CLI</a>.</p>
                  <p><span class="mx-imgBorder"><a href="media/shell.png#lightbox"><img src="media/shell.png" alt="Shell"></a></span></p>
                  <div class="NOTE"><p>Note</p><p>Classic mode only.</p></div>
                  <div class="tabGroup" id="tabgroup_1">
                    <ul role="tablist">
                      <li><a href="#tabpanel_1_azure-cli" role="tab" aria-controls="tabpanel_1_azure-cli">Azure CLI</a></li>
                      <li><a href="#tabpanel_1_azure-powershell" role="tab" aria-controls="tabpanel_1_azure-powershell">PowerShell</a></li>
                    </ul>
                    <section id="tabpanel_1_azure-cli" role="tabpanel"><pre><code class="lang-azurecli">az deployment group create</code></pre></section>
                    <section id="tabpanel_1_azure-powershell" role="tabpanel" hidden><pre><code class="lang-azurepowershell">New-AzResourceGroupDeployment</code></pre></section>
                  </div>
                  <div class="zone has-pivot" data-pivot="powershell"><p>Sign in with PowerShell.</p></div>
                  <script>track()</script>
                </div></body></html>""", UNIT);

        String html = MsLearnPages.unitHtml(unit);
        Document cleaned = Jsoup.parseBodyFragment(html);

        assertThat(cleaned.select("a").eachAttr("href")).containsExactly("https://learn.microsoft.com/en-us/cli/azure/");
        assertThat(cleaned.select("img").attr("src")).isEqualTo(MODULE + "media/shell.png");
        assertThat(cleaned.select("div.NOTE").text()).isEqualTo("Note Classic mode only.");
        assertThat(cleaned.select("p.variant-label").eachText()).containsExactly("Azure CLI", "PowerShell", "Azure PowerShell");
        assertThat(cleaned.select("code").eachAttr("class")).containsExactly("lang-azurecli", "lang-azurepowershell");
        assertThat(cleaned.select("script, ul[role=tablist], [data-pivot]")).isEmpty();
        assertThat(MsLearnPages.imageUrls(html)).containsExactly(MODULE + "media/shell.png");
    }

    @Test
    void unitWithoutTextGivesEmptyHtml() {
        Document check = Jsoup.parse("<html><body><h1>Module assessment</h1><div id=\"module-unit-content\"></div></body></html>", UNIT);

        assertThat(MsLearnPages.unitHtml(check)).isEmpty();
    }

    @Test
    void readsCatalogAnswers() {
        assertThat(MsLearnPages.catalogModules("""
                {"learningPaths":[{"uid":"learn.az104-admin-prerequisites",
                  "modules":["learn.intro-to-azure-cloud-shell","learn.azure.create-resource-manager-template-vs-code"]}]}"""))
                .containsExactly("learn.intro-to-azure-cloud-shell", "learn.azure.create-resource-manager-template-vs-code");
        assertThat(MsLearnPages.catalogUrl("""
                {"modules":[{"uid":"learn.intro-to-azure-cloud-shell","url":"%s?WT.mc_id=api_CatalogApi"}]}""".formatted(MODULE)))
                .isEqualTo(MODULE + "?WT.mc_id=api_CatalogApi");
        assertThatThrownBy(() -> MsLearnPages.catalogUrl("{\"modules\":[]}")).isInstanceOf(ImportException.class);
    }
}
