package com.example.taskmanagement.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** TaskCategoryConverter(DB の文字列 ↔ TaskCategory の通訳)の単体テスト。DB は使わない。 */
class TaskCategoryConverterTest {

    private final TaskCategoryConverter converter = new TaskCategoryConverter();

    @Test
    @DisplayName("Java → DB: 4 つの分類が、内部値の文字列になる")
    void toDatabase() {
        assertEquals("today", converter.convertToDatabaseColumn(TaskCategory.TODAY));
        assertEquals("tomorrow", converter.convertToDatabaseColumn(TaskCategory.TOMORROW));
        assertEquals("this_week", converter.convertToDatabaseColumn(TaskCategory.THIS_WEEK));
        assertEquals("completed", converter.convertToDatabaseColumn(TaskCategory.COMPLETED));
        assertNull(converter.convertToDatabaseColumn(null));
    }

    @Test
    @DisplayName("DB → Java: 内部値の文字列が、分類になる(往復しても、同じ)")
    void fromDatabase() {
        for (TaskCategory category : TaskCategory.values()) {
            assertEquals(category, converter.convertToEntityAttribute(converter.convertToDatabaseColumn(category)));
        }
        assertNull(converter.convertToEntityAttribute(null));
    }

    @Test
    @DisplayName("DB → Java: 4 つ以外の値が DB にあれば、異常として例外(黙って通さない)")
    void unknownValueInDatabase() {
        assertThrows(IllegalStateException.class, () -> converter.convertToEntityAttribute("done"));
        assertThrows(IllegalStateException.class, () -> converter.convertToEntityAttribute("Today"));
        assertThrows(IllegalStateException.class, () -> converter.convertToEntityAttribute(""));
    }
}
