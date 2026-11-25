package com.example.taskmanagement.validation;

import com.example.taskmanagement.entity.TaskCategory;
import java.time.LocalDate;

/**
 * 検証に成功した、「保存してよい形」に整えた入力。
 *
 * @param title    前後の空白を除いた、タイトル(必ず入っている)
 * @param category 分類
 * @param memo     前後の空白を除いたメモ。空のときは null(データなし)
 * @param dueDate  期限日(日付のみ)。無いときは null
 */
public record ValidatedTask(String title, TaskCategory category, String memo, LocalDate dueDate) {
}
