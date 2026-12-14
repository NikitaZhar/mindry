package com.mindry.study;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Сверка пунктов плана при сохранении (технический проект §3б, п. 2.4, 8.2; решение владельца 14.12, §203): в тексте
 * плана меток нет, поэтому новый текст сопоставляется со старым по названиям пунктов, без вопросов пользователю.
 * <ol>
 *   <li>Пункты с тем же названием в том же взаимном порядке — те же пункты (наибольшая общая подпоследовательность
 *   названий).</li>
 *   <li>Пункт, переставленный в другое место без переименования, — тот же: оставшиеся старые и новые с одинаковым
 *   названием — парами по порядку.</li>
 *   <li>Между соседними пунктами шага 1 оставшиеся старые и новые сопоставляются по порядку: пункт, переименованный на
 *   своём месте, сохраняет номер.</li>
 *   <li>Лишние старые — удалены, лишние новые — новые пункты.</li>
 * </ol>
 * Граница правила: пункт удалён, а на его место в той же правке вписан другой — новый получит номер удалённого.
 */
final class ItemMatch {

    /** Нового пункта нет среди старых. */
    static final int NEW = -1;

    private ItemMatch() {
    }

    /**
     * @param before названия пунктов сохранённого плана по порядку
     * @param after  названия пунктов нового текста по порядку
     * @return для каждого нового пункта — номер (индекс в {@code before}) старого, которым он остаётся, или {@link #NEW};
     *         каждый старый — не больше одного раза
     */
    static int[] match(List<String> before, List<String> after) {
        int[] matched = new int[after.size()];
        Arrays.fill(matched, NEW);
        boolean[] used = new boolean[before.size()];
        List<int[]> anchors = sameOrder(before, after);
        for (int[] anchor : anchors) {
            matched[anchor[1]] = anchor[0];
            used[anchor[0]] = true;
        }
        pairMoved(before, after, matched, used);
        int oldFrom = 0;
        int newFrom = 0;
        for (int[] anchor : anchors) {
            pairInOrder(matched, used, new int[] {oldFrom, anchor[0], newFrom, anchor[1]});
            oldFrom = anchor[0] + 1;
            newFrom = anchor[1] + 1;
        }
        pairInOrder(matched, used, new int[] {oldFrom, before.size(), newFrom, after.size()});
        return matched;
    }

    /** @return пары {старый, новый} с тем же названием в том же порядке — по возрастанию */
    private static List<int[]> sameOrder(List<String> before, List<String> after) {
        int[][] common = commonLengths(before, after);
        List<int[]> anchors = new ArrayList<>();
        int oldIndex = 0;
        int newIndex = 0;
        while (oldIndex < before.size() && newIndex < after.size()) {
            if (before.get(oldIndex).equals(after.get(newIndex))) {
                anchors.add(new int[] {oldIndex++, newIndex++});
            } else if (common[oldIndex + 1][newIndex] >= common[oldIndex][newIndex + 1]) {
                oldIndex++;
            } else {
                newIndex++;
            }
        }
        return anchors;
    }

    /** Несопоставленный новый пункт — первому несопоставленному старому с тем же названием (пункт переставлен). */
    private static void pairMoved(List<String> before, List<String> after, int[] matched, boolean[] used) {
        for (int newIndex = 0; newIndex < after.size(); newIndex++) {
            if (matched[newIndex] != NEW) {
                continue;
            }
            for (int oldIndex = 0; oldIndex < before.size(); oldIndex++) {
                if (!used[oldIndex] && before.get(oldIndex).equals(after.get(newIndex))) {
                    matched[newIndex] = oldIndex;
                    used[oldIndex] = true;
                    break;
                }
            }
        }
    }

    /**
     * Несопоставленные старые из {@code [oldFrom, oldTo)} и новые из {@code [newFrom, newTo)} — парами по порядку.
     *
     * @param range {oldFrom, oldTo, newFrom, newTo}
     */
    private static void pairInOrder(int[] matched, boolean[] used, int[] range) {
        int oldIndex = range[0];
        int newIndex = range[2];
        while (oldIndex < range[1] && newIndex < range[3]) {
            if (used[oldIndex]) {
                oldIndex++;
            } else if (matched[newIndex] != NEW) {
                newIndex++;
            } else {
                matched[newIndex++] = oldIndex;
                used[oldIndex++] = true;
            }
        }
    }

    /** @return {@code [i][j]} — длина общей подпоследовательности хвостов {@code before[i..]} и {@code after[j..]} */
    private static int[][] commonLengths(List<String> before, List<String> after) {
        int[][] lengths = new int[before.size() + 1][after.size() + 1];
        for (int oldIndex = before.size() - 1; oldIndex >= 0; oldIndex--) {
            for (int newIndex = after.size() - 1; newIndex >= 0; newIndex--) {
                lengths[oldIndex][newIndex] = before.get(oldIndex).equals(after.get(newIndex))
                        ? lengths[oldIndex + 1][newIndex + 1] + 1
                        : Math.max(lengths[oldIndex + 1][newIndex], lengths[oldIndex][newIndex + 1]);
            }
        }
        return lengths;
    }
}
