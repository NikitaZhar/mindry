package com.mindry.library;

import java.util.List;

/**
 * Узел оглавления: раздел и его вложенные разделы по порядку.
 *
 * @param section  раздел
 * @param children вложенные разделы
 */
public record OutlineNode(Section section, List<OutlineNode> children) {
}
