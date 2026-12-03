package com.example.taskmanagement.dto;

import com.example.taskmanagement.validation.FieldError;
import java.util.List;

/**
 * エラーの「返事」の入れ物。
 *
 * <p>message は、開発者向けの英語の短文で、入力内容を含めない。画面に出す日本語は、
 * 画面側が、code から対応づけて表示する。
 *
 * @param code    エラーの種類("VALIDATION_ERROR"、"NOT_FOUND" など)
 * @param message 開発者向けの短い説明
 * @param errors  項目ごとのエラー(検証エラーのときだけ。それ以外は、空のリスト)
 */
public record ErrorResponse(String code, String message, List<FieldError> errors) {

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(code, message, List.of());
    }
}
