package com.mindry.quiz;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Программная проверка файла вопросов по правилам §3. */
class QuizAuditTest {

    private static QuizFile.Item item(String question, List<String> options, List<Integer> answer) {
        return new QuizFile.Item("Tenants", question, options, answer, "Because the module says so.");
    }

    private static List<String> check(QuizFile.Item... items) {
        return QuizAudit.check(new QuizFile("Chapter", List.of(items)));
    }

    @Test
    void goodQuestionsPass() {
        assertThat(check(
                item("What does a tenant represent?", List.of(
                        "An individual Microsoft Entra service instance",
                        "A single Azure subscription with its directories",
                        "A resource group for identity-related resources",
                        "A network boundary of a virtual network"), List.of(0)),
                item("Which passwordless options does Entra ID support? (Choose Three)", List.of(
                        "Windows Hello for Business", "Microsoft Authenticator app", "FIDO2 security keys",
                        "Microsoft Entra Connect sync"), List.of(0, 1, 2))))
                .isEmpty();
    }

    @Test
    void correctAnswerLongerThanWrongOneAndWideSpreadAreReported() {
        assertThat(check(item("What does a tenant represent?", List.of(
                "An individual Microsoft Entra service instance in the cloud, technically speaking",
                "A single Azure subscription",
                "A resource group for identities",
                "A network boundary of something"), List.of(0))))
                .anySatisfy(problem -> assertThat(problem).contains("длиннее неверного"))
                .anySatisfy(problem -> assertThat(problem).contains("разница длины"));
    }

    @Test
    void shortCategoricalOptionsAreNotMeasured() {
        assertThat(check(item("Which feature handles this?", List.of(
                "Privileged Identity Management", "Conditional Access", "Identity Protection", "MFA"), List.of(0))))
                .isEmpty();
    }

    @Test
    void multipleAnswersNeedChooseMarkAndSingleMustNotHaveIt() {
        assertThat(check(item("Which options are supported? (Choose three)", List.of(
                "Windows Hello", "Authenticator app", "FIDO2 keys", "Connect sync"), List.of(0, 1, 2))))
                .anySatisfy(problem -> assertThat(problem).contains("(Choose Three)"));
        assertThat(check(item("Which option is supported? (Choose Two)", List.of(
                "Windows Hello", "Authenticator app", "FIDO2 keys"), List.of(0))))
                .anySatisfy(problem -> assertThat(problem).contains("один верный вариант"));
    }

    @Test
    void onlyInCorrectOptionAloneIsReported() {
        assertThat(check(item("What is true about the service?", List.of(
                "It works only with cloud identities", "It replaces Microsoft Entra ID", "It needs a domain controller",
                "It runs on premises"), List.of(0))))
                .anySatisfy(problem -> assertThat(problem).contains("only"));
    }

    @Test
    void tellWordOnOneSideAcrossFileIsReported() {
        QuizFile.Item[] items = new QuizFile.Item[3];
        for (int index = 0; index < 3; index++) {
            items[index] = item("Question number " + index + "?", List.of(
                    "It always runs as cloud", "It runs on local servers", "It needs a VPN gateway",
                    "It needs an Entra Connect"), List.of(0));
        }
        assertThat(check(items)).anySatisfy(problem -> assertThat(problem).contains("«always»"));
    }

    @Test
    void yesNoPrefixDuplicatesAndBadAnswerNumbersAreReported() {
        QuizFile.Item yes = item("Is it possible?", List.of("Yes, with a VPN", "With replica controllers", "With Entra Connect"), List.of(0));
        assertThat(check(yes)).anySatisfy(problem -> assertThat(problem).contains("Yes/No"));
        assertThat(check(yes, yes)).anySatisfy(problem -> assertThat(problem).contains("повторяет"));
        assertThat(check(item("Bad?", List.of("A", "B"), List.of(5)))).anySatisfy(problem -> assertThat(problem).contains("номера"));
        assertThat(check(item("What does the model offer?", List.of("No upfront hardware costs", "Fixed monthly bills", "Bigger datacenters"), List.of(0))))
                .isEmpty();
    }
}
