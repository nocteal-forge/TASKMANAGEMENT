package com.example.taskmanagement.dto;

import com.example.taskmanagement.entity.Task;
import java.time.Instant;
import java.time.LocalDate;

/**
 * タスク 1 件の「返事」の入れ物(一覧と詳細で共通)。Entity をそのまま外に出さず、この形に変換して返す。
 * userId は、含めない。
 *
 * @param id        タスクの id
 * @param title     タイトル
 * @param memo      メモ(無いときは null)
 * @param dueDate   期限日(日付のみ。無いときは null)。JSON では "2026-12-01" の形式
 * @param category  分類の内部値("today" など)
 * @param position  同じ利用者・分類の中での位置(1 以上)
 * @param createdAt 作成日時(UTC)。JSON では "2026-11-25T01:23:45.678901Z" の形式の文字列
 * @param updatedAt 更新日時(UTC)。画面は、この文字列を、そのまま保持する
 */
public record TaskResponse(
        Long id,
        String title,
        String memo,
        LocalDate dueDate,
        String category,
        int position,
        Instant createdAt,
        Instant updatedAt) {

    /** Entity から、返事の形に変換する。 */
    public static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getMemo(),
                task.getDueDate(),
                task.getCategory().value(),
                task.getPosition(),
                task.getCreatedAt(),
                task.getUpdatedAt());
    }
}
