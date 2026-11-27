package com.example.taskmanagement.validation;

import com.example.taskmanagement.entity.TaskCategory;
import java.time.LocalDate;

/**
 * 検証に成功した、「保存してよい形」に整えた入力。
 *
 * <p>コンストラクタを package-private(同じパッケージの中だけ)にして、
 * 別のパッケージ(Controller や Service など)からの、この型の直接の生成を制限している。
 * 生成は、同じパッケージの TaskInputValidator が行う想定である。
 * ただし、制限しているのは、この型の生成だけである。Task や Repository など、他の経路で、
 * 検証を通さずに保存される可能性まで、排除するものではない。
 */
public final class ValidatedTask {

    private final String title;
    private final TaskCategory category;
    private final String memo;
    private final LocalDate dueDate;

    /** TaskInputValidator(同じパッケージ)だけが呼べる。 */
    ValidatedTask(String title, TaskCategory category, String memo, LocalDate dueDate) {
        this.title = title;
        this.category = category;
        this.memo = memo;
        this.dueDate = dueDate;
    }

    /** 前後の空白を除いた、タイトル(必ず入っている)。 */
    public String title() {
        return title;
    }

    /** 分類。 */
    public TaskCategory category() {
        return category;
    }

    /** 前後の空白を除いたメモ。空のときは null(データなし)。 */
    public String memo() {
        return memo;
    }

    /** 期限日(日付のみ)。無いときは null。 */
    public LocalDate dueDate() {
        return dueDate;
    }
}
