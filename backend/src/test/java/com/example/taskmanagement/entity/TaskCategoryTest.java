package com.example.taskmanagement.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** TaskCategory の単体テスト(DB・Spring は使わない)。 */
class TaskCategoryTest {

    @Test
    @DisplayName("4 つの内部値が、承認済みの値と一致する")
    void values() {
        assertEquals("today", TaskCategory.TODAY.value());
        assertEquals("tomorrow", TaskCategory.TOMORROW.value());
        assertEquals("this_week", TaskCategory.THIS_WEEK.value());
        assertEquals("completed", TaskCategory.COMPLETED.value());
        assertEquals(4, TaskCategory.values().length);
    }

    @Test
    @DisplayName("表示順は、今日・明日・今週・完了の順(1〜4)")
    void displayOrder() {
        List<TaskCategory> sorted = Arrays.stream(TaskCategory.values())
                .sorted(Comparator.comparingInt(TaskCategory::displayOrder))
                .toList();
        assertEquals(
                List.of(TaskCategory.TODAY, TaskCategory.TOMORROW, TaskCategory.THIS_WEEK, TaskCategory.COMPLETED),
                sorted);
        assertEquals(1, TaskCategory.TODAY.displayOrder());
        assertEquals(4, TaskCategory.COMPLETED.displayOrder());
    }

    @Test
    @DisplayName("内部値から、対応する分類が見つかる")
    void fromValueFound() {
        for (TaskCategory category : TaskCategory.values()) {
            assertEquals(category, TaskCategory.fromValue(category.value()).orElseThrow());
        }
    }

    @Test
    @DisplayName("4 つ以外・大文字小文字違い・空・null は、見つからない")
    void fromValueNotFound() {
        String[] invalid = {"Today", "TODAY", "今日", "", " today", "today ", "done", "todo", "this-week", "thisWeek"};
        for (String value : invalid) {
            assertTrue(TaskCategory.fromValue(value).isEmpty(), "見つかってはいけない: [" + value + "]");
        }
        assertTrue(TaskCategory.fromValue(null).isEmpty());
    }
}
