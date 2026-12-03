package com.example.taskmanagement.dto;

/**
 * タスク登録の入力(画面から来る JSON を、受け取る入れ物)。DTO = Data Transfer Object。
 *
 * <p>すべての項目を、文字列のまま受け取る。期限日も、文字列で受け取り、
 * 検証部品が「存在する日付か」を、厳密に調べる(Jackson に、任せない)。
 * userId などは、受け取らない(サーバー側で、利用者を特定する)。
 *
 * @param title    タイトル(必須)
 * @param category 分類の内部値(必須。"today" など)
 * @param memo     メモ(任意)
 * @param dueDate  期限日(任意。"2026-12-01" の形式)
 */
public record CreateTaskRequest(String title, String category, String memo, String dueDate) {
}
