package com.example.taskmanagement.entity;

import java.util.Arrays;
import java.util.Optional;

/**
 * タスクの分類(今日・明日・今週・完了)。
 *
 * <p>enum(列挙型)は、「決まった選択肢だけを持つ型」。ここに書いた 4 つ以外の値は、作れない。
 * 内部値(API と DB で使う文字列)と、画面の表示順を持つ(docs/tech-stack.md 10.4 章)。
 * 講義の status(todo / in_progress / done)とは、別の概念。
 */
public enum TaskCategory {

    // 名前(内部値, 表示順)。表示順は、文字列の並びに任せず、ここで明示する。
    TODAY("today", 1),
    TOMORROW("tomorrow", 2),
    THIS_WEEK("this_week", 3),
    COMPLETED("completed", 4);

    private final String value;
    private final int displayOrder;

    TaskCategory(String value, int displayOrder) {
        this.value = value;
        this.displayOrder = displayOrder;
    }

    /** API と DB で使う内部値(例: "this_week")。 */
    public String value() {
        return value;
    }

    /** 画面に並べる順番(1 から 4)。 */
    public int displayOrder() {
        return displayOrder;
    }

    /**
     * 内部値の文字列から、対応する分類を探す。
     *
     * <p>大文字小文字を区別する("Today" は見つからない)。null や、4 つ以外の文字列は、
     * 見つからない(Optional.empty())。Optional は「値があるかもしれないし、無いかもしれない」入れ物。
     */
    public static Optional<TaskCategory> fromValue(String value) {
        return Arrays.stream(values())
                .filter(category -> category.value.equals(value))
                .findFirst();
    }
}
