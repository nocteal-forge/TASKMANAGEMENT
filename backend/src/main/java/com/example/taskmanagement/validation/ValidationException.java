package com.example.taskmanagement.validation;

import java.util.List;

/**
 * 入力検証に失敗したことを知らせる例外(エラーの「投げ込み」用)。
 *
 * <p>例外(Exception)は、「通常の流れを続けられない」ことを、呼び出し元に知らせる仕組み。
 * ここには、見つかったエラーを、すべてまとめて持たせる。
 * メッセージには、入力内容を含めない(ログなどへの意図しない漏えいを防ぐため)。
 */
public class ValidationException extends RuntimeException {

    private final List<FieldError> errors;

    public ValidationException(List<FieldError> errors) {
        super("invalid input");
        this.errors = List.copyOf(errors); // 後から書き換えられない、コピーを持つ
    }

    public List<FieldError> getErrors() {
        return errors;
    }
}
