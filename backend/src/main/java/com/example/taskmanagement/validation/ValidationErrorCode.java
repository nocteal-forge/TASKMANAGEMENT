package com.example.taskmanagement.validation;

/**
 * 入力検証のエラーコードの一覧(docs/tech-stack.md 10.3 章)。
 * 画面は、このコードから、日本語のメッセージに変換して表示する。
 */
public enum ValidationErrorCode {
    TITLE_REQUIRED,
    TITLE_TOO_LONG,
    TITLE_CONTAINS_NEWLINE,
    TITLE_INVALID_CHARACTER,
    MEMO_TOO_LONG,
    MEMO_INVALID_CHARACTER,
    CATEGORY_REQUIRED,
    CATEGORY_INVALID,
    DUE_DATE_INVALID
}
